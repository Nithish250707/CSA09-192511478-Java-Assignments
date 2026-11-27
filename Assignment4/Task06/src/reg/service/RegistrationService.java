package reg.service;

import java.sql.SQLException;
import java.util.List;
import reg.dao.RegistrationDao;
import reg.model.Event;
import reg.model.Registration;

/** Service layer: validation and business rules; no Swing, no SQL. */
public class RegistrationService {
    public static final class ValidationException extends Exception { public ValidationException(String m) { super(m); } }
    public static final class DuplicateRegistrationException extends Exception { public DuplicateRegistrationException(String m) { super(m); } }

    private final RegistrationDao dao;
    public RegistrationService(RegistrationDao dao) { this.dao = dao; }

    public void validate(String regNo, String name, String dept, String email, Event event) throws ValidationException {
        if (regNo == null || !regNo.trim().matches("\\d{9}")) throw new ValidationException("Register number must be exactly 9 digits");
        if (name == null || name.trim().length() < 2 || !name.trim().matches("[A-Za-z .]+")) throw new ValidationException("Name must contain letters only (min 2)");
        if (dept == null || dept.isBlank()) throw new ValidationException("Select a department");
        if (email == null || !email.trim().matches("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+")) throw new ValidationException("Enter a valid e-mail address");
        if (event == null) throw new ValidationException("Select an event");
    }

    public void register(String regNo, String name, String dept, String email, Event event)
            throws ValidationException, DuplicateRegistrationException, SQLException {
        validate(regNo, name, dept, email, event);
        if (dao.exists(regNo.trim(), event.id()))                 // friendly early check
            throw new DuplicateRegistrationException(regNo.trim() + " is already registered for " + event.title());
        try {
            dao.insert(regNo.trim(), name.trim(), dept, email.trim(), event.id());
        } catch (SQLException e) {
            if (e.getSQLState() != null && e.getSQLState().startsWith("23"))      // UNIQUE constraint: race-proof final check
                throw new DuplicateRegistrationException(regNo.trim() + " is already registered for " + event.title());
            throw e;
        }
    }
    public List<Event> events() throws SQLException { return dao.events(); }
    public List<Registration> page(int eventId, int size, int pageNo) throws SQLException { return dao.page(eventId, size, pageNo * size); }
    public int count(int eventId) throws SQLException { return dao.count(eventId); }
}
