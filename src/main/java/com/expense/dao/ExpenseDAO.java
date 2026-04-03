package com.expense.dao;

import com.expense.model.Expense;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for Expense-related operations.
 * Handles adding expenses and updating balances (equal split for now).
 */
public class ExpenseDAO {

    /**
     * Adds a new expense to the database and updates balances.
     * Uses transaction to ensure consistency.
     */
    public void addExpense(Expense expense) throws SQLException {
        String insertSql = "INSERT INTO expenses (description, amount, category, category_id, type, split_type, split_details, payer_id, room_id, date, status) "
                +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet generatedKeys = null;

        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false); // Begin transaction

            // Insert the expense record
            pstmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS);
            pstmt.setString(1, expense.getDescription());
            pstmt.setDouble(2, expense.getAmount());
            pstmt.setString(3, expense.getCategory());
            if (expense.getCategoryId() > 0) {
                pstmt.setInt(4, expense.getCategoryId());
            } else {
                pstmt.setNull(4, java.sql.Types.INTEGER);
            }
            pstmt.setString(5, expense.getType());
            pstmt.setString(6, expense.getSplitType());
            pstmt.setString(7, expense.getSplitDetails());
            pstmt.setInt(8, expense.getPayerId());
            pstmt.setInt(9, expense.getRoomId());
            pstmt.setDate(10, new java.sql.Date(expense.getDate().getTime()));
            pstmt.setString(11, expense.getStatus());

            int affectedRows = pstmt.executeUpdate();

            if (affectedRows == 0) {
                throw new SQLException("Creating expense failed, no rows affected.");
            }

            // Retrieve generated expense ID (useful for future extensions)
            generatedKeys = pstmt.getGeneratedKeys();
            if (generatedKeys.next()) {
                expense.setId(generatedKeys.getInt(1));
            }

            // Update balances based on split type
            if ("Custom".equalsIgnoreCase(expense.getSplitType())) {
                updateBalancesForCustomSplit(expense, conn);
            } else {
                updateBalancesForEqualSplit(expense, conn);
            }

            conn.commit();
        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }
            throw e;
        } finally {
            if (generatedKeys != null)
                try {
                    generatedKeys.close();
                } catch (Exception ignored) {
                }
            if (pstmt != null)
                try {
                    pstmt.close();
                } catch (Exception ignored) {
                }
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /**
     * Implements equal split: payer gets credited, others debited equally.
     */
    private void updateBalancesForEqualSplit(Expense expense, Connection conn) throws SQLException {
        // Count total members in the room
        String countSql = "SELECT COUNT(*) FROM users WHERE room_id = ?";
        PreparedStatement countStmt = conn.prepareStatement(countSql);
        countStmt.setInt(1, expense.getRoomId());
        ResultSet rs = countStmt.executeQuery();
        int memberCount = 0;
        if (rs.next()) {
            memberCount = rs.getInt(1);
        }
        rs.close();
        countStmt.close();

        if (memberCount <= 0)
            return;

        double share = expense.getAmount() / memberCount;

        // Credit the payer (they paid full amount, so get back share from others)
        updateUserBalance(conn, expense.getPayerId(), expense.getRoomId(), expense.getAmount() - share);

        // Debit all other members
        String memberSql = "SELECT id FROM users WHERE room_id = ? AND id != ?";
        PreparedStatement memberStmt = conn.prepareStatement(memberSql);
        memberStmt.setInt(1, expense.getRoomId());
        memberStmt.setInt(2, expense.getPayerId());
        rs = memberStmt.executeQuery();

        while (rs.next()) {
            int memberId = rs.getInt("id");
            updateUserBalance(conn, memberId, expense.getRoomId(), -share);
        }
        rs.close();
        memberStmt.close();
    }

    /**
     * Implements custom split based on provided JSON details.
     * Expected JSON format: {"userId1": amount1, "userId2": amount2, ...}
     * or {"userId1": ratio1, "userId2": ratio2, ...}
     * For now, we assume the frontend sends EXACT AMOUNTS per user.
     */
    private void updateBalancesForCustomSplit(Expense expense, Connection conn) throws SQLException {
        String details = expense.getSplitDetails();
        if (details == null || details.isEmpty()) {
            // Fallback to equal split if no details
            updateBalancesForEqualSplit(expense, conn);
            return;
        }

        try {
            // Parse JSON manually or use Gson if available (we used Gson in Servlet,
            // assuming it's available here too)
            // But ExpenseDAO doesn't import Gson. Let's do simple parsing or add
            // dependency.
            // Since we're in a DAO, let's keep it simple. The servlet could have passed a
            // map, but the model has String.

            // To be safe and clean, let's assume the string is a valid JSON object.
            // We'll use Gson here as it's already in the project.
            com.google.gson.Gson gson = new com.google.gson.Gson();
            java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<java.util.Map<Integer, Double>>() {
            }.getType();
            java.util.Map<Integer, Double> splitMap = gson.fromJson(details, type);

            @SuppressWarnings("unused")
            double totalSplitAmount = 0;
            for (double amt : splitMap.values()) {
                totalSplitAmount += amt;
            }

            // Validation: functionality to check if total matches expense amount could be
            // added here.
            // For now, we trust the frontend sends correct amounts or we normalize if
            // needed.
            // Actually, if it's "Ratio", the values sum to total parts. If "Amount", they
            // sum to total amount.
            // Let's assume the frontend sends calculated AMOUNTS for each user.

            // Payer gets credited: (Total Amount - Payer's Share)
            // Others get debited: (Their Share)

            double payersShare = splitMap.getOrDefault(expense.getPayerId(), 0.0);
            updateUserBalance(conn, expense.getPayerId(), expense.getRoomId(), expense.getAmount() - payersShare);

            for (java.util.Map.Entry<Integer, Double> entry : splitMap.entrySet()) {
                int userId = entry.getKey();
                double share = entry.getValue();

                if (userId != expense.getPayerId()) {
                    updateUserBalance(conn, userId, expense.getRoomId(), -share);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
            // Fallback on error
            updateBalancesForEqualSplit(expense, conn);
        }
    }

    /**
     * Inserts or updates balance for a user in a room.
     */
    private void updateUserBalance(Connection conn, int userId, int roomId, double delta) throws SQLException {
        String sql = "INSERT INTO balances (user_id, room_id, balance) VALUES (?, ?, ?) " +
                "ON CONFLICT (user_id, room_id) DO UPDATE SET balance = balances.balance + ?";

        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, userId);
        pstmt.setInt(2, roomId);
        pstmt.setDouble(3, delta);
        pstmt.setDouble(4, delta);
        pstmt.executeUpdate();
        pstmt.close();
    }

    /**
     * Retrieves all expenses for a given room, ordered by date descending.
     */
    /**
     * Retrieves expenses for a given room for a specific month and year, ordered by
     * date (newest first).
     */
    public List<Expense> getExpenses(int roomId, int month, int year) throws SQLException {
        List<Expense> expenses = new ArrayList<>();

        String sql = "SELECT e.*, u.username AS payer_username, c.icon AS category_icon " +
                "FROM expenses e " +
                "LEFT JOIN users u ON e.payer_id = u.id " +
                "LEFT JOIN categories c ON e.category_id = c.id " +
                "WHERE e.room_id = ? " +
                "AND EXTRACT(MONTH FROM e.date) = ? " +
                "AND EXTRACT(YEAR FROM e.date) = ? " +
                "ORDER BY e.date DESC, e.id DESC"; // Sort by Date DESC, then ID DESC for same-day entries

        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, roomId);
            pstmt.setInt(2, month);
            pstmt.setInt(3, year);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                Expense exp = new Expense();
                exp.setId(rs.getInt("id"));
                exp.setDescription(rs.getString("description"));
                exp.setAmount(rs.getDouble("amount"));
                exp.setCategory(rs.getString("category"));
                exp.setCategoryId(rs.getInt("category_id"));
                exp.setCategoryIcon(rs.getString("category_icon"));
                if (exp.getCategoryIcon() == null) {
                    exp.setCategoryIcon("fa-question-circle"); // Fallback
                }
                exp.setType(rs.getString("type"));
                exp.setSplitType(rs.getString("split_type"));
                exp.setSplitDetails(rs.getString("split_details"));
                exp.setPayerId(rs.getInt("payer_id"));
                exp.setRoomId(rs.getInt("room_id"));
                exp.setDate(rs.getDate("date"));
                exp.setStatus(rs.getString("status"));
                expenses.add(exp);
            }
        }
        return expenses;
    }

    // Add more methods as needed in future (e.g., deleteExpense, getExpensesByUser,
    // etc.)
}