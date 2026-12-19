
package com.example;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;




import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "*")
@RestController
public class ResourceController {

    @GetMapping("/api/resources")
    public List<Map<String, Object>> getResources() {
        List<Map<String, Object>> resources = new ArrayList<>();

        String sql = """
            SELECT resource_id, user_id, resource_name,
                   category, description, condition_status,
                   availability, warranty, image, status, created_at
            FROM resources
            ORDER BY created_at DESC
            """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            if (connection == null) {
                throw new SQLException("Could not connect to database.");
            }

            try (PreparedStatement statement =
                         connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {
                    Map<String, Object> resource = new LinkedHashMap<>();
                    resource.put("resource_id", result.getInt("resource_id"));
                    resource.put("user_id", result.getInt("user_id"));
                    resource.put("resource_name", result.getString("resource_name"));
                    resource.put("category", result.getString("category"));
                    resource.put("description", result.getString("description"));
                    resource.put("condition_status", result.getString("condition_status"));
                    resource.put("availability", result.getString("availability"));
                    resource.put("warranty", result.getString("warranty"));
                    resource.put("image", result.getString("image"));
                    resource.put("status", result.getString("status"));
                    resource.put("created_at", result.getTimestamp("created_at"));

                    resources.add(resource);
                }
            }
        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to fetch resources from the database.", e
            );
        }

        return resources;
    }

    @PostMapping("/api/resources")
    public Map<String, Object> addResource(
            @RequestBody Map<String, String> request) {

        String name = request.get("resource_name");
        String category = request.get("category");
        String condition = request.get("condition_status");
        String description = request.get("description");
        String availability = request.get("availability");
        String warranty = request.get("warranty");
        String userIdText = request.get("userId");

if (userIdText == null ||
        (!userIdText.equals("1") && !userIdText.equals("2"))) {
    throw new ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "A valid userId is required."
    );
}

int ownerId = Integer.parseInt(userIdText);
       

        if (name == null || name.isBlank()
                || category == null
                || condition == null || condition.isBlank()
                || description == null || description.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Please provide the resource name, category, condition and description."
            );
        }

        if (!List.of("Academic", "Personal", "Hostel").contains(category)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Invalid resource category."
            );
        }

        String sql = """
            INSERT INTO resources
                (user_id, resource_name, category, description,
                 condition_status, availability, warranty, image, status)
            VALUES (?, ?, ?, ?, ?, ?, ?, NULL, 'Available')
            """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            if (connection == null) {
                throw new SQLException("Could not connect to database.");
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS)) {

                // Demo owner: user 1. Authentication can be added later.
                statement.setInt(1, ownerId);
                statement.setString(2, name.trim());
                statement.setString(3, category);
                statement.setString(4, description.trim());
                statement.setString(5, condition);
                statement.setString(6,
                    availability == null ? "Available" : availability);
                statement.setString(7,
                    warranty == null || warranty.isBlank()
                        ? "Not Applicable" : warranty.trim());

                statement.executeUpdate();

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (keys.next()) {
                        Map<String, Object> response = new LinkedHashMap<>();
                        response.put("success", true);
                        response.put("message", "Resource published successfully.");
                        response.put("resource_id", keys.getInt(1));
                        return response;
                    }
                }
            }
        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to save resource to the database.", e
            );
        }

        throw new ResponseStatusException(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Resource was not saved."
        );
    }

    
    // CREATE A REQUEST
    @PostMapping("/api/requests")
    public Map<String, Object> createRequest(
            @RequestBody Map<String, Integer> body) {

        Integer resourceId = body.get("resourceId");
        Integer requesterId = body.get("requesterId");

        if (resourceId == null || requesterId == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "resourceId and requesterId are required."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            if (connection == null) {
                throw new SQLException("Database connection failed.");
            }

            int ownerId;

            String findOwner =
                "SELECT user_id FROM resources WHERE resource_id = ?";

            try (PreparedStatement ps = connection.prepareStatement(findOwner)) {
                ps.setInt(1, resourceId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Resource not found."
                        );
                    }
                    ownerId = rs.getInt("user_id");
                }
            }

            if (ownerId == requesterId) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot request your own resource."
                );
            }

            String duplicateSql = """
                SELECT request_id FROM resource_requests
                WHERE resource_id = ? AND requester_id = ?
                  AND status = 'Pending'
                """;

            try (PreparedStatement ps = connection.prepareStatement(duplicateSql)) {
                ps.setInt(1, resourceId);
                ps.setInt(2, requesterId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "You already have a pending request for this resource."
                        );
                    }
                }
            }

            String insertSql = """
                INSERT INTO resource_requests
                    (resource_id, requester_id, owner_id, status)
                VALUES (?, ?, ?, 'Pending')
                """;

            try (PreparedStatement ps = connection.prepareStatement(
                    insertSql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, resourceId);
                ps.setInt(2, requesterId);
                ps.setInt(3, ownerId);
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        Map<String, Object> result = new LinkedHashMap<>();
                        result.put("success", true);
                        result.put("requestId", keys.getInt(1));
                        result.put("status", "Pending");
                        result.put("message", "Request sent successfully.");
                        return result;
                    }
                }
            }

        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to create request.", e
            );
        }

        throw new ResponseStatusException(
            HttpStatus.INTERNAL_SERVER_ERROR, "Request was not created."
        );
    }


    // VIEW OUTGOING REQUESTS: REQUESTS SENT BY A STUDENT
    @GetMapping("/api/requests/outgoing")
    public List<Map<String, Object>> getOutgoingRequests(
            @RequestParam int userId) {

        return getRequestsForUser(userId, true);
    }


    // VIEW INCOMING REQUESTS: REQUESTS RECEIVED BY A STUDENT
    @GetMapping("/api/requests/incoming")
    public List<Map<String, Object>> getIncomingRequests(
            @RequestParam int userId) {

        return getRequestsForUser(userId, false);
    }


    // SHARED QUERY FOR INCOMING AND OUTGOING REQUESTS
    private List<Map<String, Object>> getRequestsForUser(
            int userId, boolean outgoing) {

        List<Map<String, Object>> requests = new ArrayList<>();

        String userColumn = outgoing ? "rr.requester_id" : "rr.owner_id";

        String sql = """
            SELECT rr.request_id, rr.resource_id, rr.requester_id,
                   rr.owner_id, rr.status, rr.requested_at,
                   r.resource_name,
                   requester.name AS requester_name,
                   owner.name AS owner_name
            FROM resource_requests rr
            JOIN resources r ON r.resource_id = rr.resource_id
            JOIN users requester ON requester.user_id = rr.requester_id
            JOIN users owner ON owner.user_id = rr.owner_id
            WHERE %s = ?
            ORDER BY rr.requested_at DESC
            """.formatted(userColumn);

        try (Connection connection = DatabaseConnection.getConnection()) {
            if (connection == null) {
                throw new SQLException("Database connection failed.");
            }

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setInt(1, userId);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("request_id", rs.getInt("request_id"));
                        item.put("resource_id", rs.getInt("resource_id"));
                        item.put("resource_name", rs.getString("resource_name"));
                        item.put("requester_id", rs.getInt("requester_id"));
                        item.put("requester_name", rs.getString("requester_name"));
                        item.put("owner_id", rs.getInt("owner_id"));
                        item.put("owner_name", rs.getString("owner_name"));
                        item.put("status", rs.getString("status"));
                        item.put("requested_at", rs.getTimestamp("requested_at"));
                        requests.add(item);
                    }
                }
            }

        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to retrieve requests.", e
            );
        }

        return requests;
    }


    // OWNER ACCEPTS OR DECLINES A REQUEST
    @PutMapping("/api/requests/{requestId}/status")
    public Map<String, Object> updateRequestStatus(
            @PathVariable int requestId,
            @RequestBody Map<String, Object> body) {

        Object userValue = body.get("userId");
        Object statusValue = body.get("status");

        if (!(userValue instanceof Number)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "A valid userId is required."
            );
        }

        if (!(statusValue instanceof String)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Status is required."
            );
        }

        int userId = ((Number) userValue).intValue();
        String status = (String) statusValue;

        if (!List.of("Accepted", "Declined").contains(status)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Status must be Accepted or Declined."
            );
        }

        String sql = """
            UPDATE resource_requests
            SET status = ?
            WHERE request_id = ?
              AND owner_id = ?
              AND status = 'Pending'
            """;

        try (Connection connection = DatabaseConnection.getConnection()) {
            if (connection == null) {
                throw new SQLException("Database connection failed.");
            }

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, status);
                ps.setInt(2, requestId);
                ps.setInt(3, userId);

                int updated = ps.executeUpdate();

                if (updated == 0) {
                    throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Request not found, you are not its owner, "
                        + "or the request is no longer pending."
                    );
                }
            }

        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to update request status.", e
            );
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("requestId", requestId);
        result.put("status", status);
        result.put("message", "Request status updated.");
        return result;
    }

}
