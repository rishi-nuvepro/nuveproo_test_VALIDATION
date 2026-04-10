package com.example.studentmanagement.validation;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;

import java.io.*;
import java.sql.*;

/**
 * Spring Boot REST API Validation Template
 * Tests CRUD operations, input validation, and database persistence.
 *
 * Pattern:
 * - Build the user's project (mvn clean install -DskipTests)
 * - Run the JAR
 * - Execute validation methods against the running API
 * - Verify database state
 * - Output results as encrypted JSON via ResultOutput
 *
 * Testcases:
 * TC001: Create Student - Valid Data
 * TC002: Get All Students
 * TC003: Get Student By ID - Exists
 * TC004: Update Student - Valid Data
 * TC005: Delete Student - Exists
 * TC006: Create Student - Missing Name
 * TC007: Create Student - Invalid Email
 * TC008: Create Student - Age Below Minimum
 * TC009: Get Student By ID - Not Found
 * TC010: Update Student - Not Found
 * TC011: Delete Student - Not Found
 * TC012: Update Student - Invalid Email
 * TC013: Update Student - Missing Name
 * TC014: Create Student - Duplicate Email
 * TC015: Application Startup - Health Check
 * TC016: Database Persistence - After Create
 * TC017: Database Persistence - After Delete
 * TC018: Create Student - Age Above Maximum
 * TC019: Update Student - Age Below Minimum
 * TC020: Get All Students - Empty List
 */
public class Validate {
    private static final String BASE_URL = "http://localhost:8080/api/students";
    private static final String windowsPath = "C:\\Users\\Administrator\\Desktop\\Project";
    private static final String linuxPath = "/home/labuser/Desktop/Project";

    private static ResultOutput resultOutput;
    private static String osName;

    // Database configuration
    private static final String DB_URL = "jdbc:h2:mem:studentdb";
    private static final String DB_USERNAME = "sa";
    private static final String DB_PASSWORD = "";

    // Marks constants
    static String MARKS6 = "6";
    static String MARKS8 = "8";
    static String MARKS10 = "10";

    // Track created IDs for cross-test references
    private static int createdStudentId = 0;
    private static int createdStudentId2 = 0;
    private static int createdStudentId3 = 0;

    public static void main(String[] args) throws InterruptedException {
        osName = System.getProperty("os.name").contains("Windows") ? "Windows" : "Linux";

        resultOutput = new ResultOutput(osName);
        resultOutput.init();

        stopServerPort(8080);

        Process process = null;

        try {
            String projectPath = (osName.equals("Windows") ? windowsPath : linuxPath);
            buildJar(projectPath);

            String jarPath = projectPath + "/target/student-management-1.0.0.jar";
            if (!new File(jarPath).exists()) {
                reportBuildFailure();
                System.exit(1);
            }

            process = runJar(jarPath, 8080);
            Thread.sleep(30000);

        } catch (Exception e) {
            reportBuildFailure();
            System.exit(1);
        } finally {
            // Run all validations
            validateTC015(); // Health check
            validateTC020(); // Get all students - empty list

            validateTC001(); // Create Student - Valid Data
            validateTC016(); // DB Persistence - After Create

            validateTC002(); // Get All Students
            validateTC003(); // Get Student By ID - Exists

            validateTC004(); // Update Student - Valid Data

            validateTC014(); // Create Student - Duplicate Email

            validateTC005(); // Delete Student - Exists
            validateTC017(); // DB Persistence - After Delete

            validateTC006(); // Create Student - Missing Name
            validateTC007(); // Create Student - Invalid Email
            validateTC008(); // Create Student - Age Below Minimum
            validateTC018(); // Create Student - Age Above Maximum

            validateTC009(); // Get Student By ID - Not Found
            validateTC010(); // Update Student - Not Found
            validateTC011(); // Delete Student - Not Found

            validateTC012(); // Update Student - Invalid Email
            validateTC013(); // Update Student - Missing Name
            validateTC019(); // Update Student - Age Below Minimum

            // Cleanup
            cleanupDatabase();
            resultOutput.updateJSON();

            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            System.exit(0);
        }
    }

    // ==================== TC015: Application Startup - Health Check ====================
    private static void validateTC015() {
        // TC015
        String desc = "TC015: Application Startup - Health Check";
        String expected = "Application should start successfully and expose /api/students endpoint";
        try {
            Response response = RestAssured.given().get(BASE_URL);
            if (response.getStatusCode() == 200) {
                resultOutput.updateResult(1, desc, "Health check passed", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC020: Get All Students - Empty List ====================
    private static void validateTC020() {
        // TC020
        String desc = "TC020: Get All Students - Empty List";
        String expected = "GET /api/students should return an empty list if no students exist";
        try {
            Response response = RestAssured.given().get(BASE_URL);
            if (response.getStatusCode() == 200 && response.body().asString().trim().equals("[]")) {
                resultOutput.updateResult(1, desc, "Returned empty list", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC001: Create Student - Valid Data ====================
    private static void validateTC001() {
        // TC001
        String desc = "TC001: Create Student - Valid Data";
        String expected = "POST /api/students should create a new student and return 201";
        String payload = "{\"name\":\"Alice Johnson\",\"email\":\"alice.johnson@example.com\",\"age\":20}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .post(BASE_URL);

            if (response.getStatusCode() == 201) {
                JSONObject json = (JSONObject) new JSONParser().parse(response.body().asString());
                createdStudentId = ((Long) json.get("id")).intValue();
                boolean dbOk = checkStudentInDb(createdStudentId, "Alice Johnson", "alice.johnson@example.com", 20);
                if (createdStudentId > 0 && dbOk) {
                    resultOutput.updateResult(1, desc, "Successfully created student with ID " + createdStudentId, expected, "Success", "", MARKS8);
                } else {
                    resultOutput.updateResult(0, desc, "Student not found in database", expected, "Failed", "", MARKS8);
                }
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS8);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS8);
        }
    }

    // ==================== TC016: Database Persistence - After Create ====================
    private static void validateTC016() {
        // TC016
        String desc = "TC016: Database Persistence - After Create";
        String expected = "After creating a student, the student should be persisted in the database";
        String payload = "{\"name\":\"Frank\",\"email\":\"frank@example.com\",\"age\":23}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .post(BASE_URL);

            if (response.getStatusCode() == 201) {
                JSONObject json = (JSONObject) new JSONParser().parse(response.body().asString());
                createdStudentId3 = ((Long) json.get("id")).intValue();
                boolean dbOk = checkStudentInDb(createdStudentId3, "Frank", "frank@example.com", 23);
                if (createdStudentId3 > 0 && dbOk) {
                    resultOutput.updateResult(1, desc, "Student persisted in DB with ID " + createdStudentId3, expected, "Success", "", MARKS6);
                } else {
                    resultOutput.updateResult(0, desc, "Student not found in database", expected, "Failed", "", MARKS6);
                }
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC002: Get All Students ====================
    private static void validateTC002() {
        // TC002
        String desc = "TC002: Get All Students";
        String expected = "GET /api/students should return a list of all students";
        try {
            Response response = RestAssured.given().get(BASE_URL);
            if (response.getStatusCode() == 200 && response.body().asString().contains("Alice Johnson")) {
                resultOutput.updateResult(1, desc, "Returned list of students", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC003: Get Student By ID - Exists ====================
    private static void validateTC003() {
        // TC003
        String desc = "TC003: Get Student By ID - Exists";
        String expected = "GET /api/students/{id} should return the student with the given ID";
        try {
            Response response = RestAssured.given().get(BASE_URL + "/" + createdStudentId);
            if (response.getStatusCode() == 200 && response.body().asString().contains("Alice Johnson")) {
                resultOutput.updateResult(1, desc, "Returned student by ID", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC004: Update Student - Valid Data ====================
    private static void validateTC004() {
        // TC004
        String desc = "TC004: Update Student - Valid Data";
        String expected = "PUT /api/students/{id} should update the student and return 200";
        String payload = "{\"name\":\"Alice Smith\",\"email\":\"alice.smith@example.com\",\"age\":21}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .put(BASE_URL + "/" + createdStudentId);
            if (response.getStatusCode() == 200) {
                boolean dbOk = checkStudentInDb(createdStudentId, "Alice Smith", "alice.smith@example.com", 21);
                if (dbOk) {
                    resultOutput.updateResult(1, desc, "Student updated in DB", expected, "Success", "", MARKS8);
                } else {
                    resultOutput.updateResult(0, desc, "Student not updated in DB", expected, "Failed", "", MARKS8);
                }
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS8);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS8);
        }
    }

    // ==================== TC014: Create Student - Duplicate Email ====================
    private static void validateTC014() {
        // TC014
        String desc = "TC014: Create Student - Duplicate Email";
        String expected = "POST /api/students with duplicate email should return 400";
        String payload = "{\"name\":\"Eve\",\"email\":\"alice.smith@example.com\",\"age\":22}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .post(BASE_URL);
            if (response.getStatusCode() == 400 && response.body().asString().contains("Email already exists")) {
                resultOutput.updateResult(1, desc, "Correctly rejected duplicate email", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC005: Delete Student - Exists ====================
    private static void validateTC005() {
        // TC005
        String desc = "TC005: Delete Student - Exists";
        String expected = "DELETE /api/students/{id} should delete the student and return 204";
        try {
            Response response = RestAssured.given().delete(BASE_URL + "/" + createdStudentId);
            if (response.getStatusCode() == 204 && !checkStudentInDb(createdStudentId)) {
                resultOutput.updateResult(1, desc, "Student deleted", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", DB check: " + checkStudentInDb(createdStudentId), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC017: Database Persistence - After Delete ====================
    private static void validateTC017() {
        // TC017
        String desc = "TC017: Database Persistence - After Delete";
        String expected = "After deleting a student, the student should not exist in the database";
        try {
            // Delete student with createdStudentId3
            Response response = RestAssured.given().delete(BASE_URL + "/" + createdStudentId3);
            boolean notInDb = !checkStudentInDb(createdStudentId3);
            if ((response.getStatusCode() == 204 || response.getStatusCode() == 200) && notInDb) {
                resultOutput.updateResult(1, desc, "Student deleted from DB", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", DB check: " + !notInDb, expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC006: Create Student - Missing Name ====================
    private static void validateTC006() {
        // TC006
        String desc = "TC006: Create Student - Missing Name";
        String expected = "POST /api/students with missing name should return 400";
        String payload = "{\"email\":\"bob@example.com\",\"age\":19}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .post(BASE_URL);
            if (response.getStatusCode() == 400 && response.body().asString().contains("Name is mandatory")) {
                resultOutput.updateResult(1, desc, "Correctly rejected missing name", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC007: Create Student - Invalid Email ====================
    private static void validateTC007() {
        // TC007
        String desc = "TC007: Create Student - Invalid Email";
        String expected = "POST /api/students with invalid email should return 400";
        String payload = "{\"name\":\"Bob\",\"email\":\"bob-at-example.com\",\"age\":19}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .post(BASE_URL);
            if (response.getStatusCode() == 400 && response.body().asString().contains("Email must be valid")) {
                resultOutput.updateResult(1, desc, "Correctly rejected invalid email", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC008: Create Student - Age Below Minimum ====================
    private static void validateTC008() {
        // TC008
        String desc = "TC008: Create Student - Age Below Minimum";
        String expected = "POST /api/students with age below 5 should return 400";
        String payload = "{\"name\":\"Charlie\",\"email\":\"charlie@example.com\",\"age\":3}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .post(BASE_URL);
            if (response.getStatusCode() == 400 && response.body().asString().contains("Age must be between 5 and 100")) {
                resultOutput.updateResult(1, desc, "Correctly rejected age below minimum", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC018: Create Student - Age Above Maximum ====================
    private static void validateTC018() {
        // TC018
        String desc = "TC018: Create Student - Age Above Maximum";
        String expected = "POST /api/students with age above 100 should return 400";
        String payload = "{\"name\":\"Grace\",\"email\":\"grace@example.com\",\"age\":120}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .post(BASE_URL);
            if (response.getStatusCode() == 400 && response.body().asString().contains("Age must be between 5 and 100")) {
                resultOutput.updateResult(1, desc, "Correctly rejected age above maximum", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC009: Get Student By ID - Not Found ====================
    private static void validateTC009() {
        // TC009
        String desc = "TC009: Get Student By ID - Not Found";
        String expected = "GET /api/students/{id} with non-existent ID should return 404";
        try {
            Response response = RestAssured.given().get(BASE_URL + "/999");
            if (response.getStatusCode() == 404) {
                resultOutput.updateResult(1, desc, "Correctly returned 404 for non-existent student", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC010: Update Student - Not Found ====================
    private static void validateTC010() {
        // TC010
        String desc = "TC010: Update Student - Not Found";
        String expected = "PUT /api/students/{id} with non-existent ID should return 404";
        String payload = "{\"name\":\"Non Existent\",\"email\":\"nonexistent@example.com\",\"age\":22}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .put(BASE_URL + "/999");
            if (response.getStatusCode() == 404) {
                resultOutput.updateResult(1, desc, "Correctly returned 404 for update non-existent", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC011: Delete Student - Not Found ====================
    private static void validateTC011() {
        // TC011
        String desc = "TC011: Delete Student - Not Found";
        String expected = "DELETE /api/students/{id} with non-existent ID should return 404";
        try {
            Response response = RestAssured.given().delete(BASE_URL + "/999");
            if (response.getStatusCode() == 404) {
                resultOutput.updateResult(1, desc, "Correctly returned 404 for delete non-existent", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC012: Update Student - Invalid Email ====================
    private static void validateTC012() {
        // TC012
        String desc = "TC012: Update Student - Invalid Email";
        String expected = "PUT /api/students/{id} with invalid email should return 400";
        // First, create a student to update
        String payloadCreate = "{\"name\":\"David\",\"email\":\"david@example.com\",\"age\":18}";
        try {
            Response createResp = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payloadCreate)
                    .post(BASE_URL);
            if (createResp.getStatusCode() == 201) {
                JSONObject json = (JSONObject) new JSONParser().parse(createResp.body().asString());
                createdStudentId2 = ((Long) json.get("id")).intValue();
                // Now, update with invalid email
                String payloadUpdate = "{\"name\":\"David\",\"email\":\"david-at-example.com\",\"age\":18}";
                Response updateResp = RestAssured.given()
                        .header("Content-Type", "application/json")
                        .body(payloadUpdate)
                        .put(BASE_URL + "/" + createdStudentId2);
                if (updateResp.getStatusCode() == 400 && updateResp.body().asString().contains("Email must be valid")) {
                    resultOutput.updateResult(1, desc, "Correctly rejected invalid email on update", expected, "Success", "", MARKS6);
                } else {
                    resultOutput.updateResult(0, desc, "Status: " + updateResp.getStatusCode() + ", Body: " + updateResp.body().asString(), expected, "Failed", "", MARKS6);
                }
            } else {
                resultOutput.updateResult(0, desc, "Could not create student for update test", expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC013: Update Student - Missing Name ====================
    private static void validateTC013() {
        // TC013
        String desc = "TC013: Update Student - Missing Name";
        String expected = "PUT /api/students/{id} with missing name should return 400";
        String payload = "{\"email\":\"david@example.com\",\"age\":18}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .put(BASE_URL + "/" + createdStudentId2);
            if (response.getStatusCode() == 400 && response.body().asString().contains("Name is mandatory")) {
                resultOutput.updateResult(1, desc, "Correctly rejected missing name on update", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== TC019: Update Student - Age Below Minimum ====================
    private static void validateTC019() {
        // TC019
        String desc = "TC019: Update Student - Age Below Minimum";
        String expected = "PUT /api/students/{id} with age below 5 should return 400";
        String payload = "{\"name\":\"Helen\",\"email\":\"helen@example.com\",\"age\":2}";
        try {
            Response response = RestAssured.given()
                    .header("Content-Type", "application/json")
                    .body(payload)
                    .put(BASE_URL + "/" + createdStudentId2);
            if (response.getStatusCode() == 400 && response.body().asString().contains("Age must be between 5 and 100")) {
                resultOutput.updateResult(1, desc, "Correctly rejected age below minimum on update", expected, "Success", "", MARKS6);
            } else {
                resultOutput.updateResult(0, desc, "Status: " + response.getStatusCode() + ", Body: " + response.body().asString(), expected, "Failed", "", MARKS6);
            }
        } catch (Exception e) {
            resultOutput.updateResult(0, desc, "Exception: " + e.getMessage(), expected, "Failed", "", MARKS6);
        }
    }

    // ==================== UTILITY METHODS ====================

    private static void reportBuildFailure() {
        resultOutput.updateResult(0, "BUILD", "Build failed", "Project should build successfully", "Failed", "", "0");
        resultOutput.updateJSON();
    }

    private static boolean checkStudentInDb(int id) {
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USERNAME, DB_PASSWORD);
             PreparedStatement stmt = conn.prepareStatement("SELECT COUNT(*) FROM students WHERE id = ?")) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
            return false;
        }
    }

    private static boolean checkStudentInDb(int id, String name, String email, int age) {
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USERNAME, DB_PASSWORD);
             PreparedStatement stmt = conn.prepareStatement("SELECT name, email, age FROM students WHERE id = ?")) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String dbName = rs.getString("name");
                    String dbEmail = rs.getString("email");
                    int dbAge = rs.getInt("age");
                    return name.equals(dbName) && email.equals(dbEmail) && age == dbAge;
                }
                return false;
            }
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
            return false;
        }
    }

    private static void cleanupDatabase() {
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USERNAME, DB_PASSWORD);
             Statement stmt = conn.createStatement()) {
            stmt.execute("DELETE FROM students");
        } catch (SQLException e) {
            System.err.println("Cleanup error: " + e.getMessage());
        }
    }

    private static String buildJar(String path) {
        try {
            ProcessBuilder pb = osName.equals("Windows")
                ? new ProcessBuilder("cmd", "/c", "mvn clean install -DskipTests")
                : new ProcessBuilder("mvn", "clean", "install", "-DskipTests");
            pb.directory(new File(path));
            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            return pb.start().waitFor() == 0 ? "Success" : "Failed";
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    private static Process runJar(String jarPath, int port) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("java", "-jar", jarPath, "--server.port=" + port);
        pb.redirectErrorStream(true);
        pb.redirectOutput(new File("service.log"));
        return pb.start();
    }

    private static void stopServerPort(int port) {
        try {
            if (osName.equals("Windows")) {
                Runtime.getRuntime().exec("cmd /c for /f \"tokens=5\" %a in ('netstat -ano ^| findstr :" + port + "') do taskkill /F /PID %a");
            } else {
                Runtime.getRuntime().exec("fuser -k " + port + "/tcp");
            }
        } catch (Exception e) {
            // Ignore
        }
    }
}