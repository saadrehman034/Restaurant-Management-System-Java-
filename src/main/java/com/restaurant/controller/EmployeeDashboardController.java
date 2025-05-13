package com.restaurant.controller;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.io.IOException;

public class EmployeeDashboardController {
    @FXML private StackPane contentArea;
    
    private int userId;
    private int restaurantId;
    private String userRole;

    public void initialize(int userId, int restaurantId, String userRole) {
        this.userId = userId;
        this.restaurantId = restaurantId;
        this.userRole = userRole;
        
        // Load default view (Orders)
        handleOrders();
    }

    @FXML
    private void handleProfile() {
        loadView("/fxml/employee-profile.fxml");
    }

    @FXML
    private void handleOrders() {
        loadView("/fxml/employee-orders.fxml");
    }

    @FXML
    private void handleDeliveries() {
        loadView("/fxml/employee-deliveries.fxml");
    }

    @FXML
    private void handleComplaints() {
        loadView("/fxml/employee-complaints.fxml");
    }

    @FXML
    private void handleFeedback() {
        loadView("/fxml/employee-feedback.fxml");
    }

    @FXML
    private void handleLogout() {
        try {
            // Load login view
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
            Parent root = loader.load();
            
            // Get the current stage
            Stage stage = (Stage) contentArea.getScene().getWindow();
            
            // Set the new scene
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showAlert("Error", "Could not load login view", Alert.AlertType.ERROR);
        }
    }

    private void loadView(String fxmlPath) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            Parent view = loader.load();
            
            // Initialize the controller with necessary data
            if (loader.getController() instanceof EmployeeProfileController) {
                ((EmployeeProfileController) loader.getController()).initialize(userId);
            } else if (loader.getController() instanceof EmployeeOrdersController) {
                ((EmployeeOrdersController) loader.getController()).initialize(userId, restaurantId);
            } else if (loader.getController() instanceof EmployeeDeliveriesController) {
                ((EmployeeDeliveriesController) loader.getController()).initialize(userId, restaurantId);
            } else if (loader.getController() instanceof EmployeeComplaintsController) {
                ((EmployeeComplaintsController) loader.getController()).initialize(userId, restaurantId);
            } else if (loader.getController() instanceof EmployeeFeedbackController) {
                ((EmployeeFeedbackController) loader.getController()).initialize(userId, restaurantId);
            }
            
            contentArea.getChildren().clear();
            contentArea.getChildren().add(view);
        } catch (IOException e) {
            e.printStackTrace();
            showAlert("Error", "Could not load view: " + fxmlPath, Alert.AlertType.ERROR);
        }
    }

    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
} 