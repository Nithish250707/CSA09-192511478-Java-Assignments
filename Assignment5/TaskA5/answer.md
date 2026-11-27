# Task A5 – Design for Correctness and Safety (K4)

## A5.1 – Transaction design: ₹500 from the hostel wallet to the canteen wallet

```
ALGORITHM TransferWallet
INPUT : connection con, fromId = hostel wallet, toId = canteen wallet, amount = 500.00
OUTPUT: both balances changed, or neither
BEGIN
1.  IF amount ≤ 0 THEN RAISE "invalid amount" END IF
2.  oldAuto ← con.getAutoCommit()
3.  con.setAutoCommit(FALSE)                                   // start ONE transaction
4.  TRY
5.      rows ← EXECUTE PreparedStatement
6.             "UPDATE wallet SET balance = balance − ? WHERE id = ? AND balance >= ?"
7.             WITH (amount, fromId, amount)
8.      IF rows ≠ 1 THEN RAISE "insufficient balance or wallet missing" END IF
9.      rows ← EXECUTE PreparedStatement
10.            "UPDATE wallet SET balance = balance + ? WHERE id = ?" WITH (amount, toId)
11.     IF rows ≠ 1 THEN RAISE "canteen wallet missing" END IF
12.     (optional) INSERT INTO wallet_log(from, to, amount, time)   // audit row in the same transaction
13.     con.commit()                                           // both updates become permanent together
14. CATCH any SQLException OR RuntimeException
15.     con.rollback()                                         // undo the debit if the credit did not happen
16.     RE-RAISE / report "transfer failed – no money moved"
17. FINALLY
18.     con.setAutoCommit(oldAuto)
19. END TRY
END
```

**Why money is never lost or created:**

* Both updates belong to one transaction, which is atomic: until `commit()`, other sessions do not see the debit (isolation), and on any failure `rollback()` restores the previous balances.
* If the *program* dies between steps 7 and 10 (crash, power cut, killed process), the transaction never commits, and the database discards it on recovery.
* The `balance >= ?` condition, together with a `CHECK (balance >= 0)` constraint, prevents overdrawing.
* Committing means durability: once `commit()` returns, the transfer survives a crash.

**Experiment** (`WalletTransaction.java`, H2 file database, a crash injected between the two updates):

| Design | Before | After the failure | Money conserved? |
|---|---|---|---|
| Two auto-commit statements | hostel 2000, canteen 100, total **2100** | hostel **1500**, canteen 100, total **1600** | ✘ ₹500 vanished |
| One transaction with commit/rollback | hostel 2000, canteen 100, total **2100** | hostel 2000, canteen 100, total **2100** | ✔ rolled back |

A normal transfer afterwards worked in both cases (canteen +500, hostel −500).

## A5.2 – Injection analysis

```java
String sql = "SELECT * FROM users WHERE id= '" + id + "' AND pwd= '" + pwd + "'";
```

**Crafted input.** The user's text is pasted *into the SQL code*, so quotes typed by the user end the string literal and the rest is parsed as SQL.

* Input `id = admin` and `pwd = ' OR '1'='1` produces:
  ```sql
  SELECT * FROM users WHERE id= 'admin' AND pwd= '' OR '1'='1'
  ```
  `AND` binds tighter than `OR`, so the condition is `(id='admin' AND pwd='') OR ('1'='1')`. The second part is always true, so **every row** is returned and the check "a row was found" succeeds without a valid password.
* Input `id = admin'--` (with any password) gives `… WHERE id= 'admin'--' AND pwd= '…'`. `--` comments out the password test, so the attacker logs in as `admin`.
* With a driver that allows multiple statements, `'; DROP TABLE users; --` could even destroy data.

**Redesign with PreparedStatement:**

```java
String sql = "SELECT pwd_hash, salt FROM users WHERE id = ?";
try (PreparedStatement ps = con.prepareStatement(sql)) {
    ps.setString(1, id);                         // sent as DATA, never parsed as SQL
    try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) return false;            // unknown user
        return slowHashEquals(pwd, rs.getString("salt"), rs.getString("pwd_hash"));   // e.g. PBKDF2/bcrypt, constant-time compare
    }
}
```

* The SQL text is fixed and compiled with `?` placeholders. The id is bound as a *value*, so `' OR '1'='1` is just a strange user name that matches no row.
* The redesign also stops storing and comparing plain passwords: it fetches the salted hash for the id and compares in Java. Even a leaked table then reveals no passwords.

Task B2 demonstrates both versions against a test database.

## Alternative Concept and Complexity Analysis – two separate auto-commit statements

**Outcome when the program fails between them:** the first `UPDATE` was committed by itself the moment it ran (auto-commit), so the debit is permanent and the credit never happens. **₹500 disappears** (measured above: total 2100 → 1600). If the order were reversed (credit first), money would be *created*. Nothing can roll the first statement back afterwards; only a manual compensation can fix it. Concurrent readers can also see the in-between state (hostel debited, canteen not yet credited).

**Time cost** (H2 file database, 5,000 transfers):

| Design | Time per transfer | Commits per transfer |
|---|---|---|
| Two auto-commit updates | 11.4 µs | 2 |
| One transaction (2 updates + 1 commit) | 8.9 µs | 1 |

Both are O(1) per transfer (two indexed single-row updates). The transaction was actually *faster*, because it makes one commit (log flush) instead of two. On a server database with a durable `fsync` per commit, the difference is larger: each commit costs a disk sync (~0.1–10 ms), so a transaction with k statements needs 1 sync instead of k. The transaction also holds row locks on both wallets until it commits. That is a few microseconds of extra contention, which is the price of correctness.

**Risk to correctness:** two auto-commit statements give no atomicity, so any crash, exception, timeout or network drop between them corrupts balances permanently. A transaction removes that risk at no extra cost, so a multi-row money movement must always be one transaction.
