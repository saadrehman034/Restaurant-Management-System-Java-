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

public class EmployeeOrdersController {
    @FXML private ComboBox<String> statusFilter;
    @FXML private ComboBox<String> typeFilter;
    @FXML private TableView<Order> ordersTable;
    @FXML private TableColumn<Order, Integer> orderIdColumn;
    @FXML private TableColumn<Order, String> customerColumn;
    @FXML private TableColumn<Order, String> timeColumn;
    @FXML private TableColumn<Order, String> typeColumn;
    @FXML private TableColumn<Order, Double> totalColumn;
    @FXML private TableColumn<Order, String> statusColumn;
    @FXML private TableColumn<Order, Void> actionColumn;
    
    @FXML private VBox orderDetailsBox;
    @FXML private TableView<OrderItem> itemsTable;
    @FXML private TableColumn<OrderItem, String> itemNameColumn;
    @FXML private TableColumn<OrderItem, Integer> quantityColumn;
    @FXML private TableColumn<OrderItem, Double> priceColumn;
    @FXML private Label totalLabel;
    @FXML private Button acceptButton;
    @FXML private Button rejectButton;
    @FXML private Button completeButton;
    
    private int userId;
    private int restaurantId;
    private ObservableList<Order> orders = FXCollections.observableArrayList();
    private ObservableList<OrderItem> orderItems = FXCollections.observableArrayList();
    private Order selectedOrder;

    public void initialize(int userId, int restaurantId) {
        this.userId = userId;
        this.restaurantId = restaurantId;
        
        setupFilters();
        setupTableColumns();
        loadOrders();
    }

    private void setupFilters() {
        statusFilter.getItems().addAll("All", "pending", "accepted", "rejected", "completed");
        statusFilter.setValue("All");
        
        typeFilter.getItems().addAll("All", "dine-in", "takeaway", "delivery");
        typeFilter.setValue("All");
        
        statusFilter.setOnAction(e -> filterOrders());
        typeFilter.setOnAction(e -> filterOrders());
    }

    private void setupTableColumns() {
        orderIdColumn.setCellValueFactory(new PropertyValueFactory<>("orderId"));
        customerColumn.setCellValueFactory(new PropertyValueFactory<>("customerName"));
        timeColumn.setCellValueFactory(new PropertyValueFactory<>("orderTime"));
        typeColumn.setCellValueFactory(new PropertyValueFactory<>("type"));
        totalColumn.setCellValueFactory(new PropertyValueFactory<>("total"));
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("status"));
        
        // Setup action column with view button
        actionColumn.setCellFactory(col -> new TableCell<>() {
            private final Button viewButton = new Button("View");
            
            {
                viewButton.setOnAction(e -> {
                    Order order = getTableView().getItems().get(getIndex());
                    showOrderDetails(order);
                });
            }
            
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : viewButton);
            }
        });
        
        // Setup order items table columns
        itemNameColumn.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        quantityColumn.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        priceColumn.setCellValueFactory(new PropertyValueFactory<>("price"));
    }

    private void loadOrders() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            String query = "SELECT o.*, c.name as customerName, p.totalAmount " +
                          "FROM Odr o " +
                          "JOIN Customer c ON o.UserID = c.UserID " +
                          "LEFT JOIN payment p ON o.OrderID = p.OrderID " +
                          "WHERE o.restaurantID = ? " +
                          "ORDER BY o.OrderTime DESC";
            
            try (PreparedStatement pstmt = conn.prepareStatement(query)) {
                pstmt.setInt(1, restaurantId);
                ResultSet rs = pstmt.executeQuery();
                
                orders.clear();
                while (rs.next()) {
                    Order order = new Order(
                        rs.getInt("OrderID"),
                        rs.getString("customerName"),
                        rs.getTimestamp("OrderTime").toLocalDateTime(),
                        rs.getString("orderType"),
                        rs.getDouble("totalAmount"),
                        rs.getString("status")
                    );
                    orders.add(order);
                }
                
                ordersTable.setItems(orders);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Could not load orders", Alert.AlertType.ERROR);
        }
    }

    private void filterOrders() {
        String status = statusFilter.getValue();
        String type = typeFilter.getValue();
        
        ObservableList<Order> filteredOrders = FXCollections.observableArrayList();
        
        for (Order order : orders) {
            boolean statusMatch = status.equals("All") || order.getStatus().equals(status);
            boolean typeMatch = type.equals("All") || order.getType().equals(type);
            
            if (statusMatch && typeMatch) {
                filteredOrders.add(order);
            }
        }
        
        ordersTable.setItems(filteredOrders);
    }

    private void showOrderDetails(Order order) {
        selectedOrder = order;
        orderDetailsBox.setVisible(true);
        
        try (Connection conn = DatabaseConnection.getConnection()) {
            String query = "SELECT oi.*, m.itemName, m.price " +
                          "FROM OrderItem oi " +
                          "JOIN MenuItem m ON oi.menuItemID = m.menuItemID " +
                          "WHERE oi.OrderID = ?";
            
            try (PreparedStatement pstmt = conn.prepareStatement(query)) {
                pstmt.setInt(1, order.getOrderId());
                ResultSet rs = pstmt.executeQuery();
                
                orderItems.clear();
                double total = 0;
                
                while (rs.next()) {
                    OrderItem item = new OrderItem(
                        rs.getString("itemName"),
                        rs.getInt("quantity"),
                        rs.getDouble("price")
                    );
                    orderItems.add(item);
                    total += item.getPrice() * item.getQuantity();
                }
                
                itemsTable.setItems(orderItems);
                totalLabel.setText(String.format("Total: $%.2f", total));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Could not load order details", Alert.AlertType.ERROR);
        }
        
        // Update button visibility based on order status
        acceptButton.setVisible(order.getStatus().equals("pending"));
        rejectButton.setVisible(order.getStatus().equals("pending"));
        completeButton.setVisible(order.getStatus().equals("accepted"));
    }

    @FXML
    private void handleAcceptOrder() {
        updateOrderStatus("accepted");
    }

    @FXML
    private void handleRejectOrder() {
        updateOrderStatus("rejected");
    }

    @FXML
    private void handleCompleteOrder() {
        updateOrderStatus("completed");
    }

    private void updateOrderStatus(String newStatus) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            String query = "UPDATE Odr SET status = ? WHERE OrderID = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(query)) {
                pstmt.setString(1, newStatus);
                pstmt.setInt(2, selectedOrder.getOrderId());
                pstmt.executeUpdate();
                
                showAlert("Success", "Order status updated successfully", Alert.AlertType.INFORMATION);
                handleCloseDetails();
                loadOrders();
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Error", "Could not update order status", Alert.AlertType.ERROR);
        }
    }

    @FXML
    private void handleCloseDetails() {
        orderDetailsBox.setVisible(false);
        selectedOrder = null;
    }

    @FXML
    private void handleRefresh() {
        loadOrders();
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    // Inner classes for data models
    public static class Order {
        private int orderId;
        private String customerName;
        private LocalDateTime orderTime;
        private String type;
        private double total;
        private String status;

        public Order(int orderId, String customerName, LocalDateTime orderTime, 
                    String type, double total, String status) {
            this.orderId = orderId;
            this.customerName = customerName;
            this.orderTime = orderTime;
            this.type = type;
            this.total = total;
            this.status = status;
        }

        // Getters
        public int getOrderId() { return orderId; }
        public String getCustomerName() { return customerName; }
        public String getOrderTime() { 
            return orderTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")); 
        }
        public String getType() { return type; }
        public double getTotal() { return total; }
        public String getStatus() { return status; }
    }

    public static class OrderItem {
        private String itemName;
        private int quantity;
        private double price;

        public OrderItem(String itemName, int quantity, double price) {
            this.itemName = itemName;
            this.quantity = quantity;
            this.price = price;
        }

        // Getters
        public String getItemName() { return itemName; }
        public int getQuantity() { return quantity; }
        public double getPrice() { return price; }
    }
} 