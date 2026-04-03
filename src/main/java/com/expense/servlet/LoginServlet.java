package com.expense.servlet;

import com.expense.dao.UserDAO;
import com.expense.model.User;
import jakarta.servlet.http.*;
import jakarta.servlet.*;
import java.io.IOException;

public class LoginServlet extends HttpServlet {
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String username = request.getParameter("username");
        String password = request.getParameter("password");
        UserDAO dao = new UserDAO();
        User user = null;
        try {
            user = dao.loginUser(username, password);
        } catch (Exception e) {
            e.printStackTrace();
            response.sendRedirect("index.html?error=db_error");
            return;
        }
        if (user != null) {
            HttpSession session = request.getSession();
            session.setAttribute("user", user);
            response.sendRedirect("dashboard.html");
        } else {
            response.sendRedirect("index.html?error=invalid");
        }
    }
}