package com.expense.servlet;

import com.expense.dao.DatabaseConnection;
import com.expense.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.google.gson.JsonObject;

public class DashboardServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        PrintWriter out = response.getWriter();
        JsonObject json = new JsonObject();

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            json.addProperty("error", "Not logged in");
            out.print(json.toString());
            return;
        }

        User user = (User) session.getAttribute("user");
        int roomId = user.getRoomId();

        try (Connection conn = DatabaseConnection.getConnection()) {
            // Room Details
            String roomSql = "SELECT code, name FROM rooms WHERE id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(roomSql)) {
                stmt.setInt(1, roomId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        json.addProperty("roomCode", rs.getString("code"));
                        json.addProperty("roomName", rs.getString("name"));
                    }
                }
            }

            // Room Members with Roles
            com.google.gson.JsonArray membersArray = new com.google.gson.JsonArray();
            String membersSql = "SELECT username, role FROM users WHERE room_id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(membersSql)) {
                stmt.setInt(1, roomId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        JsonObject member = new JsonObject();
                        member.addProperty("username", rs.getString("username"));
                        member.addProperty("role", rs.getString("role"));
                        membersArray.add(member);
                    }
                }
            }
            json.add("membersList", membersArray);

            // Current Month Name
            java.time.LocalDate now = java.time.LocalDate.now();
            String currentMonth = now.getMonth().getDisplayName(java.time.format.TextStyle.FULL,
                    java.util.Locale.ENGLISH);
            json.addProperty("currentMonth", currentMonth);

            // Logged-in Username
            json.addProperty("loggedInUser", user.getUsername());
            json.addProperty("loggedInRole", user.getRole());

            // Total Expenses (Current Month)
            String totalSql = "SELECT COALESCE(SUM(amount), 0) AS total FROM expenses WHERE room_id = ? AND EXTRACT(MONTH FROM date) = ? AND EXTRACT(YEAR FROM date) = ?";
            try (PreparedStatement stmt = conn.prepareStatement(totalSql)) {
                stmt.setInt(1, roomId);
                stmt.setInt(2, now.getMonthValue());
                stmt.setInt(3, now.getYear());
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        json.addProperty("totalExpenses", rs.getDouble("total"));
                    }
                }
            }

            // Pending Balance (sum of positive balances = amount owed to group)
            String pendingSql = "SELECT COALESCE(SUM(balance), 0) AS pending FROM balances WHERE room_id = ? AND balance > 0";
            try (PreparedStatement stmt = conn.prepareStatement(pendingSql)) {
                stmt.setInt(1, roomId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        json.addProperty("pendingBalance", rs.getDouble("pending"));
                    }
                }
            }

            // Room Members count
            String countSql = "SELECT COUNT(*) AS count FROM users WHERE room_id = ?";
            try (PreparedStatement stmt = conn.prepareStatement(countSql)) {
                stmt.setInt(1, roomId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        json.addProperty("roomMembers", rs.getInt("count"));
                    }
                }
            }

            // Recent Activity
            com.expense.dao.ActivityLogDAO activityDAO = new com.expense.dao.ActivityLogDAO();
            java.util.List<com.expense.model.ActivityLog> logs = activityDAO.getRecentActivity(roomId);
            com.google.gson.JsonArray logsArray = new com.google.gson.JsonArray();
            for (com.expense.model.ActivityLog log : logs) {
                com.google.gson.JsonObject l = new com.google.gson.JsonObject();
                l.addProperty("username", log.getUsername());
                l.addProperty("action", log.getAction());
                l.addProperty("details", log.getDetails());
                l.addProperty("date", log.getCreatedAt().toString());
                logsArray.add(l);
            }
            json.add("recentActivity", logsArray);

        } catch (SQLException e) {
            e.printStackTrace();
            json.addProperty("error", "Database error: " + e.getMessage());
        }

        out.print(json.toString());
        out.flush();
    }
}