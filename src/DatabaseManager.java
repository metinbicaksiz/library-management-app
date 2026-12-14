import java.sql.*;

public class DatabaseManager {
    private static DatabaseManager instance;
    private static final String DB_URL = "jdbc:sqlite:library.db";

    // Login lockout policy
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final long LOCKOUT_MILLIS = 5 * 60 * 1000;

    // Used to spend the same hashing time for unknown usernames as for real ones
    private static final String DUMMY_HASH = PasswordUtil.hash("dummy-password-1");

    private DatabaseManager() {}

    public static DatabaseManager getInstance() {
        if (instance == null) instance = new DatabaseManager();
        return instance;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL);
    }

    public void initializeDatabase() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            // Users table with role
            stmt.execute("CREATE TABLE IF NOT EXISTS users (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "username TEXT UNIQUE NOT NULL, " +
                    "password TEXT NOT NULL, " +
                    "full_name TEXT, " +
                    "role TEXT NOT NULL CHECK(role IN ('ADMIN', 'LIBRARIAN')), " +
                    "must_change_password INTEGER NOT NULL DEFAULT 0, " +
                    "failed_attempts INTEGER NOT NULL DEFAULT 0, " +
                    "locked_until INTEGER NOT NULL DEFAULT 0)");

            // Books table with unique code
            stmt.execute("CREATE TABLE IF NOT EXISTS books (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "book_code TEXT UNIQUE NOT NULL, " +
                    "title TEXT NOT NULL, " +
                    "author TEXT NOT NULL, " +
                    "isbn TEXT, " +
                    "category TEXT, " +
                    "quantity INTEGER DEFAULT 1, " +
                    "available INTEGER DEFAULT 1)");

            stmt.execute("CREATE TABLE IF NOT EXISTS members (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, " +
                    "email TEXT UNIQUE, " +
                    "phone TEXT, " +
                    "address TEXT, " +
                    "join_date TEXT)");

            stmt.execute("CREATE TABLE IF NOT EXISTS transactions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "book_id INTEGER, " +
                    "member_id INTEGER, " +
                    "issue_date TEXT, " +
                    "due_date TEXT, " +
                    "return_date TEXT, " +
                    "status TEXT, " +
                    "issued_by TEXT, " +
                    "FOREIGN KEY(book_id) REFERENCES books(id), " +
                    "FOREIGN KEY(member_id) REFERENCES members(id))");

            migrateUsersTable(conn);

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Upgrades databases created by older versions: adds the security columns and
    // replaces plaintext passwords with hashes. Plaintext passwords were exposed in the
    // database file, so those users must choose a new password at their next login.
    private void migrateUsersTable(Connection conn) throws SQLException {
        addColumnIfMissing(conn, "users", "must_change_password", "INTEGER NOT NULL DEFAULT 0");
        addColumnIfMissing(conn, "users", "failed_attempts", "INTEGER NOT NULL DEFAULT 0");
        addColumnIfMissing(conn, "users", "locked_until", "INTEGER NOT NULL DEFAULT 0");

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id, password FROM users");
             PreparedStatement upd = conn.prepareStatement(
                     "UPDATE users SET password=?, must_change_password=1 WHERE id=?")) {
            while (rs.next()) {
                String stored = rs.getString("password");
                if (!PasswordUtil.isHashed(stored)) {
                    upd.setString(1, PasswordUtil.hash(stored));
                    upd.setInt(2, rs.getInt("id"));
                    upd.executeUpdate();
                }
            }
        }
    }

    private void addColumnIfMissing(Connection conn, String table, String column, String definition)
            throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) return;
            }
        }
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    public boolean hasUsers() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users")) {
            return rs.next() && rs.getInt(1) > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public int countAdmins() throws SQLException {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users WHERE role='ADMIN'")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public void createUser(String username, String password, String fullName, String role,
                           boolean mustChangePassword) throws SQLException {
        String sql = "INSERT INTO users (username, password, full_name, role, must_change_password) " +
                "VALUES (?,?,?,?,?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            pstmt.setString(2, PasswordUtil.hash(password));
            pstmt.setString(3, fullName);
            pstmt.setString(4, role);
            pstmt.setInt(5, mustChangePassword ? 1 : 0);
            pstmt.executeUpdate();
        }
    }

    // Sets a new password; also clears any lockout on the account
    public void setPassword(int userId, String password, boolean mustChangePassword) throws SQLException {
        String sql = "UPDATE users SET password=?, must_change_password=?, " +
                "failed_attempts=0, locked_until=0 WHERE id=?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, PasswordUtil.hash(password));
            pstmt.setInt(2, mustChangePassword ? 1 : 0);
            pstmt.setInt(3, userId);
            pstmt.executeUpdate();
        }
    }

    // Returns the admin with this username, or null if there is none
    public User findAdmin(String username) throws SQLException {
        String sql = "SELECT id, username, full_name, role FROM users WHERE username=? AND role='ADMIN'";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (!rs.next()) return null;
                return new User(rs.getInt("id"), rs.getString("username"),
                        rs.getString("full_name"), rs.getString("role"));
            }
        }
    }

    public AuthResult authenticate(String username, String password) {
        String sql = "SELECT * FROM users WHERE username=?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (!rs.next()) {
                    PasswordUtil.verify(password, DUMMY_HASH);
                    return AuthResult.failure(AuthResult.Status.INVALID);
                }

                int id = rs.getInt("id");
                long now = System.currentTimeMillis();
                long lockedUntil = rs.getLong("locked_until");
                if (lockedUntil > now) {
                    return AuthResult.locked(lockedUntil);
                }

                if (!PasswordUtil.verify(password, rs.getString("password"))) {
                    int attempts = rs.getInt("failed_attempts") + 1;
                    long newLock = 0;
                    if (attempts >= MAX_FAILED_ATTEMPTS) {
                        newLock = now + LOCKOUT_MILLIS;
                        attempts = 0;
                    }
                    try (PreparedStatement upd = conn.prepareStatement(
                            "UPDATE users SET failed_attempts=?, locked_until=? WHERE id=?")) {
                        upd.setInt(1, attempts);
                        upd.setLong(2, newLock);
                        upd.setInt(3, id);
                        upd.executeUpdate();
                    }
                    return newLock > 0 ? AuthResult.locked(newLock)
                            : AuthResult.failure(AuthResult.Status.INVALID);
                }

                try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE users SET failed_attempts=0, locked_until=0 WHERE id=?")) {
                    upd.setInt(1, id);
                    upd.executeUpdate();
                }
                return AuthResult.success(new User(
                        id,
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getString("role"),
                        rs.getInt("must_change_password") == 1
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return AuthResult.failure(AuthResult.Status.ERROR);
        }
    }

    public static class AuthResult {
        public enum Status { SUCCESS, INVALID, LOCKED, ERROR }

        public final Status status;
        public final User user;
        public final long lockedUntil;

        private AuthResult(Status status, User user, long lockedUntil) {
            this.status = status;
            this.user = user;
            this.lockedUntil = lockedUntil;
        }

        static AuthResult success(User user) { return new AuthResult(Status.SUCCESS, user, 0); }
        static AuthResult failure(Status status) { return new AuthResult(status, null, 0); }
        static AuthResult locked(long until) { return new AuthResult(Status.LOCKED, null, until); }
    }
}
