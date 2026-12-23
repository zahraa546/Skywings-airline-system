package airlinesystem.dao;

import airlinesystem.config.DatabaseConnection;
import airlinesystemModels.InternalMessage;

import java.sql.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Simple shared "Team Chat" - every Admin and Employee posts into the same channel,
 * everyone sees everyone's messages. Good enough for a small airline back office;
 * not a private 1-to-1 DM system.
 */
public class InternalMessageDAO {

    public boolean sendMessage(int senderUserId, String senderName, String senderRole, String text) {
        String sql = "INSERT INTO InternalMessage (sender_user_id, sender_name, sender_role, message_text) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, senderUserId);
            stmt.setString(2, senderName);
            stmt.setString(3, senderRole);
            stmt.setString(4, text);

            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /** Most recent messages, oldest first (ready to render top-to-bottom in a chat view). */
    public List<InternalMessage> getRecentMessages(int limit) {
        List<InternalMessage> messages = new ArrayList<>();
        String sql = "SELECT * FROM InternalMessage ORDER BY sent_at DESC, message_id DESC LIMIT ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, limit);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                messages.add(mapMessage(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        Collections.reverse(messages);
        return messages;
    }

    /** Messages with an id greater than lastSeenId - used for lightweight polling refresh. */
    public List<InternalMessage> getMessagesSince(int lastSeenId) {
        List<InternalMessage> messages = new ArrayList<>();
        String sql = "SELECT * FROM InternalMessage WHERE message_id > ? ORDER BY message_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, lastSeenId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                messages.add(mapMessage(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return messages;
    }

    private InternalMessage mapMessage(ResultSet rs) throws SQLException {
        return new InternalMessage(
            rs.getInt("message_id"),
            rs.getInt("sender_user_id"),
            rs.getString("sender_name"),
            rs.getString("sender_role"),
            rs.getString("message_text"),
            rs.getTimestamp("sent_at")
        );
    }
}
