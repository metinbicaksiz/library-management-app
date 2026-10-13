public class User {
    private int id;
    private String username, fullName, role;
    private boolean mustChangePassword;

    public User(int id, String username, String fullName, String role) {
        this(id, username, fullName, role, false);
    }

    public User(int id, String username, String fullName, String role, boolean mustChangePassword) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.role = role;
        this.mustChangePassword = mustChangePassword;
    }

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getFullName() { return fullName; }
    public String getRole() { return role; }
    public boolean mustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean value) { mustChangePassword = value; }

    public boolean isAdmin() { return "ADMIN".equals(role); }
    public boolean isLibrarian() { return "LIBRARIAN".equals(role); }
}

// Session.java - Singleton to hold current user
class Session {
    private static User currentUser;

    public static void setCurrentUser(User user) { currentUser = user; }
    public static User getCurrentUser() { return currentUser; }
    public static void logout() { currentUser = null; }
    public static boolean isAdmin() {
        return currentUser != null && currentUser.isAdmin();
    }
}
