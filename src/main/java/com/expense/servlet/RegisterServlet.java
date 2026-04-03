package com.expense.servlet;

import com.expense.dao.UserDAO;
import com.expense.model.User;
import jakarta.servlet.http.*;
import jakarta.servlet.*;
import java.io.IOException;

public class RegisterServlet extends HttpServlet {
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String username = request.getParameter("username");
        String password = request.getParameter("password");
        String role = request.getParameter("role");
        String roomCode = request.getParameter("roomCode");

        UserDAO dao = new UserDAO();
        int roomId = -1;
        try {
            roomId = dao.getRoomIdByCode(roomCode);
        } catch (Exception e) {
            e.printStackTrace();
            response.sendRedirect("index.html?error=db_error");
            return;
        }

        if (roomId == -1) {
            response.sendRedirect("index.html?error=invalid_code");
            return;
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(password);
        user.setRole(role);
        user.setRoomId(roomId);

        try {
            dao.registerUser(user);
            response.sendRedirect("index.html?success=registered");
        } catch (Exception e) {
            e.printStackTrace();
            String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
            String errorParam = (msg.contains("duplicate") || msg.contains("unique")) ? "duplicate_user" : "db_error";
            response.sendRedirect("index.html?error=" + errorParam);
        }
    }
}