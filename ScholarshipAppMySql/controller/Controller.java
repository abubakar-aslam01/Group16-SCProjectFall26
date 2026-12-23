package controller;

import model.Model;
import model.Model.*;
import view.*;

import java.awt.Frame;
import java.io.File;
import java.util.List;

/**
 * THE CONTROLLER (the "C" of MVC).
 *
 * One class between the screens (Views) and the data (Model):
 *   - a View never touches the Model: it calls a method of the Controller
 *   - the Controller passes the request to the Model and gives the answer back to the View
 *   - the Controller also decides which screen opens next (navigation / menu linkage)
 */
public class Controller {
    private final Model model;

    public Controller(Model model) { this.model = model; }

    /** Starts the program: shows the login screen. */
    public void start() { new LoginView(this).setVisible(true); }

    // =====================================================================
    //  NAVIGATION: which screen opens next
    // =====================================================================
    public void showMainMenu()                          { new MainMenu(this).setVisible(true); }
    public void showManageUsers()                       { new ManageUsersView(this).setVisible(true); }
    public void showManagePrograms()                    { new ManageProgramsView(this).setVisible(true); }
    public void showManageScholarships()                { new ManageScholarshipsView(this).setVisible(true); }
    public void showAdvertise(Integer scholarshipId)    { new AdvertiseView(this, scholarshipId).setVisible(true); }
    public void showAvailableScholarships()             { new ScholarshipListView(this).setVisible(true); }
    public void showScholarshipDetails(int id)          { new ScholarshipDetailsView(this, id).setVisible(true); }
    public void showApplyForm(Scholarship s)            { new ApplicationFormView(this, s).setVisible(true); }
    public void showMyApplications()                    { new ApplicationStatusView(this).setVisible(true); }
    public void showApplications()                      { new ApplicationListView(this).setVisible(true); }
    public void showReview(int applicationId)           { new ReviewApplicationView(this, applicationId).setVisible(true); }
    public void showDatabaseViewer()                    { new DatabaseViewerView(this).setVisible(true); }

    public void logout() {
        model.logout();
        for (Frame f : Frame.getFrames()) f.dispose();
        start();
    }
    public void exit() { System.exit(0); }

    // =====================================================================
    //  OBSERVER: views ask to be told when the Model's data changes
    // =====================================================================
    public void addChangeListener(Runnable r)    { model.addChangeListener(r); }
    public void removeChangeListener(Runnable r) { model.removeChangeListener(r); }

    // =====================================================================
    //  REQUESTS from the views, passed to the Model
    // =====================================================================
    // ----- login / users -----
    public User getCurrentUser() { return model.getCurrentUser(); }

    public Result login(String username, String password) {
        Result r = model.login(username, password);
        if (r.ok()) showMainMenu();                        // success: open the menu for this user
        return r;
    }
    public List<Object[]> listUsers(String search)      { return model.listUsers(search); }
    public Object[] getUser(int userId)                 { return model.getUser(userId); }
    public Result saveUser(Integer userId, String username, String email, String password, String role,
                           String rollNo, String fullName, Integer programId, String cgpa, boolean active) {
        return model.saveUser(userId, username, email, password, role, rollNo, fullName, programId, cgpa, active);
    }
    public Result setUserActive(int userId, boolean active) { return model.setUserActive(userId, active); }

    // ----- programs -----
    public List<Object[]> listPrograms()        { return model.listPrograms(); }
    public List<Object[]> listActivePrograms()  { return model.listActivePrograms(); }
    public Result saveProgram(Integer id, String code, String name, boolean active) { return model.saveProgram(id, code, name, active); }

    // ----- scholarships -----
    public Scholarship getScholarship(int id)               { return model.getScholarship(id); }
    public List<Scholarship> listScholarships()             { return model.listScholarships(); }
    public List<Scholarship> listDraftScholarships()        { return model.listDraftScholarships(); }
    public List<Scholarship> listAvailableScholarships(String search, String category) {
        return model.listAvailableScholarships(model.getCurrentUser().programId, search, category);
    }
    public Result saveScholarship(Integer id, String name, String category, Integer programId, String amount, String deadline,
                                  String minCgpa, String maxIncome, String criteria, String description) {
        return model.saveScholarship(id, name, category, programId, amount, deadline, minCgpa, maxIncome, criteria, description);
    }
    public Result closeScholarship(int id)                              { return model.closeScholarship(id); }
    public Result advertise(Integer scholarshipId, String publish, String end) { return model.advertise(scholarshipId, publish, end); }

    // ----- applications -----
    public String[] docTypes() { return Model.DOC_TYPES; }
    public boolean hasApplied(int scholarshipId)  { return model.hasApplied(model.getCurrentUser().studentId, scholarshipId); }
    public boolean hasApprovedScholarship()       { return model.hasApprovedScholarship(model.getCurrentUser().studentId); }
    public Result submitApplication(Scholarship s, String income, String docType, File file, boolean confirmed) {
        return model.submitApplication(s, income, docType, file, confirmed);
    }
    public List<Object[]> myApplications(String status)          { return model.myApplications(status); }
    public List<Object[]> applicationHistory(int applicationId)  { return model.applicationHistory(applicationId); }
    public List<Object[]> listApplications(int scholarshipId, String status, String rollNo) { return model.listApplications(scholarshipId, status, rollNo); }
    public Object[] applicationDetail(int applicationId)         { return model.applicationDetail(applicationId); }
    public Result markUnderReview(int applicationId, String remarks) { return model.markUnderReview(applicationId, remarks); }
    public Result approve(int applicationId, String remarks)         { return model.approve(applicationId, remarks); }
    public Result reject(int applicationId, String remarks)          { return model.reject(applicationId, remarks); }

    // ----- database viewer -----
    public List<String> tableNames()              { return model.tableNames(); }
    public List<String> columnNames(String t)     { return model.columnNames(t); }
    public List<Object[]> tableRows(String t)     { return model.tableRows(t); }
    public String createSqlOf(String t)           { return model.createSqlOf(t); }
    public List<String> getSqlLog()               { return model.getSqlLog(); }
}
