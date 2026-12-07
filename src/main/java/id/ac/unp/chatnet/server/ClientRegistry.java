package id.ac.unp.chatnet.server;

import id.ac.unp.chatnet.common.model.UserInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry thread-safe untuk seluruh koneksi client dan pengguna yang sedang online.
 */
public class ClientRegistry {
    private final Set<ClientHandler> connections = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, ClientHandler> onlineUsers = new ConcurrentHashMap<>();

    public void addConnection(ClientHandler handler) {
        if (handler != null) {
            connections.add(handler);
        }
    }

    public void removeConnection(ClientHandler handler) {
        if (handler == null) {
            return;
        }
        connections.remove(handler);
        String username = handler.getUsername();
        if (username != null) {
            onlineUsers.remove(normalize(username), handler);
        }
    }

    public boolean tryAuthenticate(String username, ClientHandler handler) {
        if (username == null || handler == null) {
            return false;
        }
        return onlineUsers.putIfAbsent(normalize(username), handler) == null;
    }

    public void logout(String username, ClientHandler handler) {
        if (username != null && handler != null) {
            onlineUsers.remove(normalize(username), handler);
        }
    }

    public boolean isOnline(String username) {
        return username != null && onlineUsers.containsKey(normalize(username));
    }

    public ClientHandler getByUsername(String username) {
        return username == null ? null : onlineUsers.get(normalize(username));
    }

    public Collection<ClientHandler> getAllConnections() {
        return List.copyOf(connections);
    }

    public List<UserInfo> getOnlineUserInfos() {
        List<UserInfo> list = new ArrayList<>();
        for (ClientHandler handler : onlineUsers.values()) {
            UserInfo info = handler.getUserInfo();
            if (info != null) {
                list.add(info);
            }
        }
        return list;
    }

    public int getOnlineCount() {
        return onlineUsers.size();
    }

    public int getConnectionCount() {
        return connections.size();
    }

    public void broadcastLine(String line) {
        for (ClientHandler handler : onlineUsers.values()) {
            handler.sendLine(line);
        }
    }

    public void broadcastAllConnections(String line) {
        for (ClientHandler handler : connections) {
            handler.sendLine(line);
        }
    }

    public boolean sendToUser(String username, String line) {
        ClientHandler target = getByUsername(username);
        if (target != null) {
            target.sendLine(line);
            return true;
        }
        return false;
    }

    private String normalize(String username) {
        return username.toLowerCase(Locale.ROOT);
    }
}
