package IKT222.Assignment4;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import freemarker.template.TemplateExceptionHandler;

import org.mindrot.jbcrypt.BCrypt;

@SuppressWarnings("serial")
public class AppServlet extends HttpServlet {

  private static final String CONNECTION_URL = "jdbc:sqlite:db.sqlite3";
  private static final String AUTH_QUERY = "SELECT password FROM user WHERE username= ?";
  private static final String SEARCH_QUERY = "SELECT * FROM patient WHERE surname LIKE ?";

  private final Configuration fm = new Configuration(Configuration.VERSION_2_3_28);
  private Connection database;

  @Override
  public void init() throws ServletException {
    configureTemplateEngine();
    connectToDatabase();
//    hashAllPasswords();
  }

  private void configureTemplateEngine() throws ServletException {
    try {
      fm.setDirectoryForTemplateLoading(new File("./templates"));
      fm.setDefaultEncoding("UTF-8");
      fm.setTemplateExceptionHandler(TemplateExceptionHandler.HTML_DEBUG_HANDLER);
      fm.setLogTemplateExceptions(false);
      fm.setWrapUncheckedExceptions(true);
    } catch (IOException error) {
      throw new ServletException(error.getMessage());
    }
  }

  private void connectToDatabase() throws ServletException {
    try {
      database = DriverManager.getConnection(CONNECTION_URL);
    } catch (SQLException error) {
      throw new ServletException(error.getMessage());
    }
  }

  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response)
      throws ServletException, IOException {
    try {
      Template template = fm.getTemplate("login.html");
      template.process(null, response.getWriter());
      response.setContentType("text/html");
      response.setStatus(HttpServletResponse.SC_OK);
    } catch (TemplateException error) {
      response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }
  }

  @Override
  protected void doPost(HttpServletRequest request, HttpServletResponse response)
      throws ServletException, IOException {
    // Get form parameters
    String username = request.getParameter("username");
    String password = request.getParameter("password");
    String surname = request.getParameter("surname");

    try {
      if (authenticated(username, password)) {
        // Get search results and merge with template
        Map<String, Object> model = new HashMap<>();
        model.put("records", searchResults(surname));
        Template template = fm.getTemplate("details.html");
        template.process(model, response.getWriter());
      } else {
        Template template = fm.getTemplate("invalid.html");
        template.process(null, response.getWriter());
      }
      response.setContentType("text/html");
      response.setStatus(HttpServletResponse.SC_OK);
    } catch (Exception error) {
      response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }
  }


  private boolean authenticated(String username, String password) throws SQLException {
      try {
          java.sql.PreparedStatement pQuery = database.prepareStatement(AUTH_QUERY);
          pQuery.setString(1, username);
          ResultSet rs = pQuery.executeQuery();

          while (rs.next()) {
              String storedHash = rs.getString("password");
              if (checkPassword(password, storedHash)) {
                  return true;
              }
          }
          return false;
      } catch (SQLException e) {
          throw new RuntimeException(e);
      }
  }

  private List<Record> searchResults(String surname) throws SQLException {
    List<Record> records = new ArrayList<>();
//    String query = String.format(SEARCH_QUERY, surname);
    java.sql.PreparedStatement pQuery = database.prepareStatement(SEARCH_QUERY);
    try {
//      Statement stmt = database.createStatement();
      pQuery.setString(1, surname);
      ResultSet results = pQuery.executeQuery();
      while (results.next()) {
        Record rec = new Record();
        rec.setSurname(results.getString(2));
        rec.setForename(results.getString(3));
        rec.setAddress(results.getString(4));
        rec.setDateOfBirth(results.getString(5));
        rec.setDoctorId(results.getString(6));
        rec.setDiagnosis(results.getString(7));
        records.add(rec);
      }
    } catch (SQLException e) {
        throw new RuntimeException(e);
    }
    return records;
  }

  private String hash(String password){
      String salt = BCrypt.gensalt();
      return BCrypt.hashpw(password, salt);
  }
  private boolean checkPassword(String password, String hash){
      return BCrypt.checkpw(password, hash);
  }

  // Called once to hash all passwords in the database
  private void hashAllPasswords(){
      String selectSql = "SELECT id, password FROM user";
      try {
          Statement selectStmt = database.createStatement();
          ResultSet rs = selectStmt.executeQuery(selectSql);

          while (rs.next()) {

              int id = rs.getInt("id");
              String password = rs.getString("password");

              String hashed = hash(password);

              String updateSql = "UPDATE user SET password = '%s' WHERE id = '%d'";
              updateSql = String.format(updateSql, hashed, id);

              try (Statement updateStmt = database.createStatement()) {
                  updateStmt.executeUpdate(updateSql);
              }
          }
      } catch (SQLException e) {
          throw new RuntimeException(e);
      }
  }

}
