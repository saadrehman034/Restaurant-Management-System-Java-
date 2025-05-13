package com.restaurant.controller;

import com.restaurant.util.DatabaseConnection;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class EmployeeComplaintsController {
    @FXML private ComboBox<String> statusFilter;
    @FXML private TableView<Complaint> complaintsTable;
    @FXML private TableColumn<Complaint, Integer> orderIdColumn;
    @FXML private TableColumn<Complaint, String> customerColumn;
    @FXML private TableColumn<Complaint, String> complaintColumn;
    @FXML private TableColumn<Complaint, String> timeColumn;
    @FXML private TableColumn<Complaint, String> statusColumn;
    @FXML private TableColumn<Complaint, Void> actionColumn;
    
    @FXML private VBox responseBox;
    @FXML private TextArea responseArea;
    
    private int userId;
    private int restaurantId;
    private ObservableList<Complaint> complaints = FXCollections.observableArrayList();
    private Complaint selectedComplaint;

    public void initialize(int userId, int restaurantId) {
        this.userId = userId;
        this.restaurantId = restaurantId;
        
        setupFilters();
        setupTableColumns();
        loadComplaints();
    }

    private void setupFilters() {
        statusFilter.getItems().addAll("All", "pending", "responded", "resolved");
        statusFilter.setValue("All");
        
        statusFilter.setOnAction(e -> filterComplaints());
    }

    private void setupTableColumns() {
        orderIdColumn.setCellValueFactory(new PropertyValueFactory<>("orderId"));
        customerColumn.setCellValueFactory(new PropertyValueFactory<>("customerName"));
        complaintColumn.setCellValueFactory(new PropertyValueFactory<>("message"));
        timeColumn.setCellValueFactory(new PropertyValueFactory<>("time"));
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("status"));
        
        // Setup action column with respond button
        actionColumn.setCellFactory(col -> new TableCell<>() {
            private final Button respondButton = new Button("Respond");
            
            {
                respondButton.setOnAction(e -> {
                    Complaint complaint = getTableView().getItems().get(getIndex());
                    showResponseBox(complaint);
                });
            }
            
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : respondButton);
            }
        });
    }

    private void loadComplaints() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            String query = "SELECT c.*, o.OrderID, cu.name as customerName, cr.response, cr.responseTime " +
                          "FROM Complaint c " +
                          "JOIN Odr o ON c.orderID = o.OrderID " +
                          "JOIN Customer cu ON o.UserID = cu.UserID " +
                          "LEFT JOIN ComplaintResponse cr ON c.complaintID = cr.complaintID " +
                          "WHERE o.restaurantID = ? " +
                          "ORDER BY c.complaintTime DESC";
            
            try (PreparedStatement pstmt = conn.prepareStatement(query)) {
                pstmt.setInt(1, restaurantId);
                ResultSet rs = pstmt.executeQuery();
                
                complaints.clear();
                while (rs.next()) {
                    Complaint complaint = new Complaint(
                        rs.getInt("OrderID"),
                        rs.getString("customerName"),
                        rs.getString("message"),
                        rs.getTimestamp("complaintTime").toLocalDateTime(),
                        rs.getString("status"),
                        rs.getString("response"),
                        rs.getTimestamp("responseTime") != null ? 
                            rs.getTimestamp("responseTime").toLocalDateTime() : null
                    );
                    complaints.add(complaint);
                }
                
                complaintsTable.setItems(complaints);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Could not load complaints", Alert.AlertType.ERROR);
        }
    }

    private void filterComplaints() {
        String status = statusFilter.getValue();
        
        ObservableList<Complaint> filteredComplaints = FXCollections.observableArrayList();
        
        for (Complaint complaint : complaints) {
            if (status.equals("All") || complaint.getStatus().equals(status)) {
                filteredComplaints.add(complaint);
            }
        }
        
        complaintsTable.setItems(filteredComplaints);
    }

    private void showResponseBox(Complaint complaint) {
        selectedComplaint = complaint;
        responseBox.setVisible(true);
        responseArea.clear();
        
        if (complaint.getResponse() != null) {
            responseArea.setText(complaint.getResponse());
        }
    }

    @FXML
    private void handleSubmitResponse() {
        if (selectedComplaint == null) {
            return;
        }

        String response = responseArea.getText().trim();
        if (response.isEmpty()) {
            showAlert("Error", "Please enter a response", Alert.AlertType.ERROR);
            return;
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            // Insert or update complaint response
            String query = "INSERT INTO ComplaintResponse (complaintID, response, responseTime) " +
                          "VALUES ((SELECT complaintID FROM Complaint WHERE orderID = ?), ?, NOW()) " +
                          "ON DUPLICATE KEY UPDATE response = ?, responseTime = NOW()";
            
            try (PreparedStatement pstmt = conn.prepareStatement(query)) {
                pstmt.setInt(1, selectedComplaint.getOrderId());
                pstmt.setString(2, response);
                pstmt.setString(3, response);
                pstmt.executeUpdate();
            }

            // Update complaint status
            String updateQuery = "UPDATE Complaint SET status = 'responded' WHERE orderID = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(updateQuery)) {
                pstmt.setInt(1, selectedComplaint.getOrderId());
                pstmt.executeUpdate();
            }

            showAlert("Success", "Response submitted successfully", Alert.AlertType.INFORMATION);
            handleCloseResponse();
            loadComplaints();
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Could not submit response", Alert.AlertType.ERROR);
        }
    }

    @FXML
    private void handleCloseResponse() {
        responseBox.setVisible(false);
        selectedComplaint = null;
        responseArea.clear();
    }

    @FXML
    private void handleRefresh() {
        loadComplaints();
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    // Inner class for complaint data model
    public static class Complaint {
        private int orderId;
        private String customerName;
        private String message;
        private LocalDateTime complaintTime;
        private String status;
        private String response;
        private LocalDateTime responseTime;

        public Complaint(int orderId, String customerName, String message, 
                        LocalDateTime complaintTime, String status, String response, 
                        LocalDateTime responseTime) {
            this.orderId = orderId;
            this.customerName = customerName;
            this.message = message;
            this.complaintTime = complaintTime;
            this.status = status;
            this.response = response;
            this.responseTime = responseTime;
        }

        // Getters
        public int getOrderId() { return orderId; }
        public String getCustomerName() { return customerName; }
        public String getMessage() { return message; }
        public String getTime() { 
            return complaintTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")); 
        }
        public String getStatus() { return status; }
        public String getResponse() { return response; }
    }
} 