# Task B2 – Engineer an Adversarial Input (K4)

**Local test database:** `test_users.sql` creates a `users` table with three made-up accounts in an in-memory H2 database, created only for this run. No real credentials are involved.

## 1. Attacking the login check

`LoginCheck.java` implements the unsafe check from A5.2 exactly (`"SELECT * FROM users WHERE id= '" + id + "' AND pwd= '" + pwd + "'"`) and the `PreparedStatement` redesign. For the alternative analysis it also implements two "patches": quote-escaping, and regex validation. Real output:

| Input id | Input password | Intent | **Unsafe concatenation** | **PreparedStatement** | Escape quotes | Regex whitelist |
|---|---|---|---|---|---|---|
| `192511478` | `nithish@123` | valid login | accepted | accepted | accepted | accepted |
| `192511478` | `wrong` | wrong password | rejected | rejected | rejected | rejected |
| `admin` | `' OR '1'='1` | tautology | **ACCEPTED as admin (ADMIN)** | rejected | rejected | rejected |
| `admin'--` | `anything` | comment out the password test | **ACCEPTED as admin (ADMIN)** | rejected | rejected | rejected |
| `' OR 1=1 --` | `x` | log in as the first row | **ACCEPTED as admin (ADMIN)** | rejected | rejected | rejected |
| `admin` | `x' UNION SELECT 'admin','x','ADMIN` | forge a result row | **ACCEPTED as admin (ADMIN)** | rejected | rejected | rejected |
| `o'brien` | `irish#1` | a *legitimate* user whose id contains `'` | **SQL error** (syntax error) | accepted ✔ | accepted | **wrongly rejected** |

The SQL that the unsafe version actually executed for the tautology was:

```sql
SELECT * FROM users WHERE id= 'admin' AND pwd= '' OR '1'='1'
```

Because `AND` binds tighter than `OR`, the condition is `(id='admin' AND pwd='') OR TRUE`, which is true for every row. **Four different crafted inputs gained administrator access without the password. The `PreparedStatement` version rejected all four**, because `?` parameters are sent as values and never parsed as SQL.

### What each adversarial input reveals about the original design

* **Tautology `' OR '1'='1`:** user data is mixed with SQL *code*. Whoever controls the data controls the logic of the query.
* **`admin'--`:** the attacker does not even need to guess the structure of the condition. A comment removes the password check entirely, so knowing a user name is enough.
* **`' OR 1=1 --`:** the code takes "the first row returned" as the user, so the attacker gets whichever account happens to come first, usually the administrator.
* **`UNION SELECT`:** the attacker can make the query *return rows that do not exist in the table*, including choosing their own role.
* **`o'brien`:** the unsafe version also breaks *honest* users. It throws a syntax error, which is also an information leak, because the error shows the SQL text. The flaw is a correctness bug as well as a security bug.
* **Plain-text passwords:** passwords are compared in SQL as plain text, so any injection that reads the table (UNION) would also reveal every password. Store salted hashes instead (A5.2).

## 2. Attacking the bus-pass file store

`damaged_passes.csv` was built deliberately, and the B1 store was run against it (`DamagedFileTest.java`):

| Line | Damage | Store's response |
|---|---|---|
| 3 | wrong number of fields (5) | skipped: `expected 7 fields, found 5` |
| 4 | non-numeric amount `FOUR THOUSAND` | skipped: `NumberFormatException`; `find(100003)` → not found |
| 5 | empty line | skipped: `empty` |
| 6 | name with an embedded comma and quotes (valid, but tricky) | parsed correctly: `Kumar, R. "Ravi"` |
| 7 | unclosed quote | skipped: `unbalanced quote` |
| 8 | date in the wrong format `31/05/2027` | skipped: `DateTimeParseException` |
| 2, 9 | valid | returned normally: `listByRoute(2)` = [100001, 100005, 100008]; `find(100008)` = found |

**What it reveals:**

* The given `PassStore` (split on commas, check `length == 5`) catches only *field-count* damage. A non-numeric amount or a bad date would have passed its check and failed later, wherever the value is used.
* It would also mis-parse a legitimate name containing a comma: wrongly as damaged, or worse, shifted into the wrong columns.
* Robust parsing must validate **every field's type**, honour quoting, report the line number for repair, and never let one bad line hide the valid records around it. The B1 store does this: 3 valid passes were still found among 5 damaged lines.

## Alternative Concept and Complexity Analysis – escaping quotes or regex validation instead of `PreparedStatement`

```java
// (a) escape quotes, then concatenate
String sql = "SELECT * FROM users WHERE id= '" + id.replace("'", "''") + "' AND pwd= '" + pwd.replace("'", "''") + "'";
// (b) whitelist validation, then concatenate
if (!id.matches("[A-Za-z0-9]{1,30}") || !pwd.matches("[A-Za-z0-9!@#$%^&*]{1,60}")) reject();
String sql = "SELECT * FROM users WHERE id= '" + id + "' AND pwd= '" + pwd + "'";
```

Both stopped my four attacks on H2, but they are **weaker** than parameters:

* **Escaping depends on the database dialect.**
  * MySQL (unlike H2 here) also treats backslash as an escape character in strings. The input `\' OR 1=1 -- ` becomes `\'' OR 1=1 -- ` after doubling quotes. MySQL reads `\'` as a literal quote, and the next `'` closes the string, so the injection works again.
  * Multibyte character-set tricks (GBK) have bypassed `addslashes`-style escaping in the past.
  * Every query writer must remember to escape *every* value, in *every* query, with the right function for that database.
* **Escaping does not protect non-string contexts.** In `"... WHERE route = " + escape(input)`, an input of `7 OR 1=1` contains no quotes, so nothing is escaped and the injection succeeds.
* **Regex validation is a blacklist or whitelist guess.** It rejected the **legitimate user `o'brien`** (a false rejection). A whitelist loose enough for real names and passwords ("allow apostrophes", "allow spaces") reopens the hole. Validation is useful for *business rules* (a register number is 9 digits) but is not an injection defence.
* **`PreparedStatement` separates code from data structurally.** The SQL is parsed *before* any value is bound, so no value can change the query's structure, in any dialect and any context. It also handled `o'brien` correctly with no special code.

**Time cost per query** (measured, 20,000 logins):

| Approach | Time per query |
|---|---|
| String-built `Statement` | 2.2 µs |
| `PreparedStatement`, prepared each time | 2.0 µs |
| `PreparedStatement`, prepared once and re-used | **1.1 µs** |
| Regex validation alone (before the query) | 0.46 µs extra |

* Escaping or validation adds O(L) work per query (L = input length): one `replace` or regex pass over each value, on top of the full parse and plan of a new SQL string every time.
* A `PreparedStatement` is O(L) to bind the values, and when re-used the database **skips re-parsing and re-planning**. It was the fastest option here, about 2× faster than the string-built version.
* The safest option is therefore also the cheapest, and there is no performance argument for the alternatives.
