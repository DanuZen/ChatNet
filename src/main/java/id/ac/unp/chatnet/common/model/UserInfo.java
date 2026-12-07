package id.ac.unp.chatnet.common.model;

/**
 * Model data ringkas pengguna.
 */
public class UserInfo {
    private long id;
    private String username;
    private String displayName;
    private boolean online;
    private String createdAt;
    private String lastLogin;

    public UserInfo() {
    }

    public UserInfo(long id, String username, String displayName, boolean online) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.online = online;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public boolean isOnline() {
        return online;
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getLastLogin() {
        return lastLogin;
    }

    public void setLastLogin(String lastLogin) {
        this.lastLogin = lastLogin;
    }
}
