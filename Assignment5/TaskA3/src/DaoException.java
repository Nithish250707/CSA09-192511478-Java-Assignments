/** Hides SQLException from the service/GUI layers. */
public class DaoException extends Exception {
    public DaoException(String msg, Throwable cause) { super(msg, cause); }
}
