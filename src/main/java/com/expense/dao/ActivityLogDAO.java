package com.expense.dao;

import com.expense.model.ActivityLog;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ActivityLogDAO {

    public void logActivity(ActivityLog log) {
        String sql = "INSERT INTO activity_logs (user_id, action, details) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, log.getUserId());
            pstmt.setString(2, log.getAction());
            pstmt.setString(3, log.getDetails());
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace(); // Log failure shouldn't stop flow, but good to know
        }
    }

    public List<ActivityLog> getRecentActivity(int roomId) {
        List<ActivityLog> logs = new ArrayList<>();
        // Join with users to filter by room and get usernames
        String sql = "SELECT a.*, u.username FROM activity_logs a " +
                "JOIN users u ON a.user_id = u.id " +
                "WHERE u.room_id = ? " +
                "ORDER BY a.created_at DESC LIMIT 20";

        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, roomId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    ActivityLog log = new ActivityLog();
                    log.setId(rs.getInt("id"));
                    log.setUserId(rs.getInt("user_id"));
                    log.setUsername(rs.getString("username"));
                    log.setAction(rs.getString("action"));
                    log.setDetails(rs.getString("details"));
                    log.setCreatedAt(rs.getTimestamp("created_at"));
                    logs.add(log);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return logs;
    }
}
