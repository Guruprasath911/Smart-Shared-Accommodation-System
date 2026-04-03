# Smart Shared Accommodation Expense & Auto Settlement System

**Smart Shared Expense Manager** is a web-based application designed to streamline the management and automated settlement of shared accommodation expenses. It offers an easy-to-use platform for roommates or flatmates to log expenses, calculate shares, and settle balances efficiently.

## Features
- **Expense Logging**: Easily record shared expenses across different categories.
- **Automated Settlement calculations**: The system calculates "who owes who" seamlessly.
- **Dashboard & Analytics**: Visual breakdown of your expenses and balances.
- **User Management**: Secure login and participant tracking.

## Technology Stack
- **Backend Language**: Java (Jakarta EE / Servlets)
- **Frontend**: HTML, CSS, JavaScript
- **Database**: PostgreSQL (Supabase)
- **Build Tool**: Maven

## Setup & Run Local Server
1. Clone the repository.
2. In `src/main/java/com/expense/dao/DatabaseConnection.java`, provide your direct Supabase database credentials (**URL**, **Username**, and **Password**).
3. Import the database schema from `schema.sql`, `V2_schema_updates.sql`, and `V3_role_update.sql`.
4. Run `mvn clean install` followed by `mvn jetty:run` (or run it on Tomcat locally).
5. The application will be accessible at `http://localhost:8080/SharedExpenseManager`.

---
*Developed as part of an MCA Project Report.*
