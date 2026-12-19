
package com.example;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "*")
@RestController
public class SkillController {

    // 1. GET all skills, optionally filtered by type
    @GetMapping("/api/skills")
    public List<Map<String, Object>> getSkills(
            @RequestParam(required = false) String type) {

        List<Map<String, Object>> skills = new ArrayList<>();

        String sql = """
            SELECT s.skill_id, s.user_id, s.skill_name,
                   s.skill_type, s.description, s.created_at
            FROM skills s
            WHERE (? IS NULL OR s.skill_type = ?)
            ORDER BY s.created_at DESC
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, type);
            ps.setString(2, type);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> skill = new LinkedHashMap<>();
                    skill.put("skill_id", rs.getInt("skill_id"));
                    skill.put("user_id", rs.getInt("user_id"));
                    skill.put("skill_name", rs.getString("skill_name"));
                    skill.put("skill_type", rs.getString("skill_type"));
                    skill.put("description", rs.getString("description"));
                    skill.put("created_at", rs.getTimestamp("created_at"));
                    skills.add(skill);
                }
            }

            return skills;

        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to fetch skills.", e
            );
        }
    }

    // 2. ADD a skill
    @PostMapping("/api/skills")
    public Map<String, Object> addSkill(
            @RequestBody Map<String, Object> body) {

        String name = body.get("skillName") == null
                ? "" : body.get("skillName").toString().trim();

        String type = body.get("skillType") == null
                ? "" : body.get("skillType").toString();

        String description = body.get("description") == null
                ? "" : body.get("description").toString();

        int userId = readId(body.get("userId"), "userId");

        if (name.isEmpty() || name.length() > 100) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Skill name must contain 1 to 100 characters."
            );
        }

        if (!type.equals("Can Teach") &&
            !type.equals("Want to Learn")) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Skill type must be Can Teach or Want to Learn."
            );
        }

        String sql = """
            INSERT INTO skills (user_id, skill_name, skill_type, description)
            VALUES (?, ?, ?, ?)
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, userId);
            ps.setString(2, name);
            ps.setString(3, type);
            ps.setString(4, description);

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("success", true);
                    result.put("skillId", keys.getInt(1));
                    result.put("message", "Skill added successfully.");
                    return result;
                }
            }

            throw new SQLException("Could not retrieve the new skill ID.");

        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to save skill.", e
            );
        }
    }

    // 3. SEND a request to learn a skill
    @PostMapping("/api/skill-requests")
    public Map<String, Object> sendSkillRequest(
            @RequestBody Map<String, Object> body) {

        int skillId = readId(body.get("skillId"), "skillId");
        int requesterId = readId(body.get("requesterId"), "requesterId");

        String sql = """
            SELECT user_id FROM skills
            WHERE skill_id = ? AND skill_type = 'Can Teach'
            """;

        try (Connection con = DatabaseConnection.getConnection()) {

            int ownerId;

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, skillId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Teaching skill not found."
                        );
                    }

                    ownerId = rs.getInt("user_id");
                }
            }

            if (ownerId == requesterId) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot request your own skill."
                );
            }

            String duplicateSql = """
                SELECT request_id FROM skill_requests
                WHERE skill_id = ? AND requester_id = ?
                  AND status = 'Pending'
                """;

            try (PreparedStatement ps = con.prepareStatement(duplicateSql)) {
                ps.setInt(1, skillId);
                ps.setInt(2, requesterId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "You already have a pending request for this skill."
                        );
                    }
                }
            }

            String insertSql = """
                INSERT INTO skill_requests
                    (skill_id, requester_id, skill_owner_id, status)
                VALUES (?, ?, ?, 'Pending')
                """;

            try (PreparedStatement ps = con.prepareStatement(
                    insertSql, java.sql.Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, skillId);
                ps.setInt(2, requesterId);
                ps.setInt(3, ownerId);
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("success", true);
                    result.put("status", "Pending");

                    if (keys.next()) {
                        result.put("requestId", keys.getInt(1));
                    }

                    result.put("message", "Skill request sent.");
                    return result;
                }
            }

        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to send skill request.", e
            );
        }
    }

    // 4. VIEW outgoing requests
    @GetMapping("/api/skill-requests/outgoing")
    public List<Map<String, Object>> getOutgoing(
            @RequestParam int userId) {

        return getRequests(userId, false);
    }

    // 5. VIEW incoming requests
    @GetMapping("/api/skill-requests/incoming")
    public List<Map<String, Object>> getIncoming(
            @RequestParam int userId) {

        return getRequests(userId, true);
    }

    private List<Map<String, Object>> getRequests(
            int userId, boolean incoming) {

        List<Map<String, Object>> requests = new ArrayList<>();

        String sql = """
            SELECT r.request_id, r.skill_id, s.skill_name,
                   r.requester_id, r.skill_owner_id,
                   r.status, r.requested_at
            FROM skill_requests r
            JOIN skills s ON s.skill_id = r.skill_id
            WHERE %s = ?
            ORDER BY r.requested_at DESC
            """.formatted(incoming ? "r.skill_owner_id" : "r.requester_id");

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("request_id", rs.getInt("request_id"));
                    row.put("skill_id", rs.getInt("skill_id"));
                    row.put("skill_name", rs.getString("skill_name"));
                    row.put("requester_id", rs.getInt("requester_id"));
                    row.put("skill_owner_id", rs.getInt("skill_owner_id"));
                    row.put("status", rs.getString("status"));
                    row.put("requested_at", rs.getTimestamp("requested_at"));
                    requests.add(row);
                }
            }

            return requests;

        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to fetch skill requests.", e
            );
        }
    }

    // 6. ACCEPT or DECLINE a skill request
    @PutMapping("/api/skill-requests/{requestId}/status")
    public Map<String, Object> updateRequest(
            @PathVariable int requestId,
            @RequestBody Map<String, Object> body) {

        int userId = readId(body.get("userId"), "userId");
        String status = body.get("status") == null
                ? "" : body.get("status").toString();

        if (!status.equals("Accepted") && !status.equals("Declined")) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Status must be Accepted or Declined."
            );
        }

        String sql = """
            UPDATE skill_requests
            SET status = ?
            WHERE request_id = ?
              AND skill_owner_id = ?
              AND status = 'Pending'
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, status);
            ps.setInt(2, requestId);
            ps.setInt(3, userId);

            if (ps.executeUpdate() == 0) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Request not found, not pending, or not owned by this user."
                );
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("status", status);
            return result;

        } catch (SQLException e) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unable to update skill request.", e
            );
        }
    }

    private int readId(Object value, String field) {
        if (!(value instanceof Number number) || number.intValue() <= 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                field + " must be a positive number."
            );
        }

        return number.intValue();
    }
}
