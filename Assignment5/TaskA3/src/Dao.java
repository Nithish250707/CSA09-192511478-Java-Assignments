import java.util.List;
import java.util.Optional;

/** Generic data-access interface: T = entity type, K = primary-key type. */
public interface Dao<T, K> {
    void insert(T entity) throws DaoException;
    Optional<T> findById(K id) throws DaoException;
    List<T> findAll() throws DaoException;
    boolean update(T entity) throws DaoException;
    boolean delete(K id) throws DaoException;
}
