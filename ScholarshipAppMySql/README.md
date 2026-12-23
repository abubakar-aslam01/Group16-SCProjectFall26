# Scholarship Management System - MVC version (CS 322)

Java Swing + MySQL. Needs a JDK 11 or newer and XAMPP (MySQL + phpMyAdmin).

## Database setup
1. Open the XAMPP Control Panel and Start **Apache** and **MySQL**.
2. Run the program (below). It creates the database `scholarship_db`, the tables and sample data.
3. Open http://localhost/phpmyadmin and click `scholarship_db`.

Default login is user `root` with an empty password on port 3306. To change it, edit the
MySQL settings in `model/Model.java`. `database.sql` has the table design (optional import).

## Run
- Mac / Linux:  `./run.sh`   (first time: `chmod +x run.sh`)
- Windows:      `run.bat`

Manual way (inside this folder; on Windows use `;` instead of `:` and `\` instead of `/`):

    mkdir -p out
    javac -cp mariadb-jdbc.jar -d out Main.java Test.java model/*.java view/*.java controller/*.java
    java -cp "out:mariadb-jdbc.jar" Main

To reset the data, drop `scholarship_db` in phpMyAdmin and run the program again.

## Demo logins
    admin        / admin12345   (Administration)
    student.one  / student123   (BS, CGPA 3.40)
    student.two  / student123   (BS, CGPA 3.80)

## MVC structure (one Model, one Controller, many Views)

    Main.java                      creates Model, then Controller, then starts the login screen
    model/Model.java               THE MODEL      - all data, the database (MySQL/JDBC), all business rules
    controller/Controller.java     THE CONTROLLER - receives requests from the views, calls the model, opens the next screen
    view/*.java                    THE VIEWS      - the Swing screens (no database code, no business rules)
    Test.java                      console test of the Model (no windows)

How the parts talk:

    View  --(user clicks Save)-->  Controller  --(asks)-->  Model  --(SQL)-->  MySQL
    View  <--(Result: errors or success)--  Controller  <--  Model
    Model --(data changed: notify listeners)--> open Views refresh themselves   (Observer pattern)

Rules:
1. A View never calls the Model. It only calls the Controller.
2. The Model never knows about screens.
3. The Controller never has business rules or SQL; it only passes requests and chooses the next screen.

## Views
LoginView, MainMenu, ManageUsersView, ManageProgramsView, ManageScholarshipsView, AdvertiseView,
ScholarshipListView, ScholarshipDetailsView, ApplicationFormView, ApplicationStatusView,
ApplicationListView, ReviewApplicationView, DatabaseViewerView, and BaseView (common look).

## Console test (optional)
    java -cp "out:mariadb-jdbc.jar" Test      (uses a separate database, scholarship_test)
