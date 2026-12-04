## System Setup Configurations

### Standard setup
#### IntelliJ Run Configuration — Gemini AI Study Advice

1. Open Run → Edit Configurations.
2. Select the Application configuration for app.Main. If none exists, create
   an Application configuration named Main, set Main class to app.Main,
   and select this project's module for the classpath. Select JDK 11 as the
   configuration's JRE, keep the working directory at the repository root,
   and keep the Build before-launch task enabled. Leave Program arguments empty.
3. Open the Environment variables editor. If the field is hidden, enable it
   through Modify options → Environment variables.
4. Add these two environment variables using your existing values:

   GEMINI_API_KEY = <your Gemini API key>
   GEMINI_MODEL   = <your chosen Gemini model ID>

   Replace the placeholders with the actual values. Enter the bare model ID
   without a models/ prefix, quotation marks, or surrounding whitespace.
5. Click Apply, then OK. Stop any running planner instance and run Main again
   so the new process receives the variables.
6. Sign up and log in, create a task, then open Monitoring. AI study advice is
   generated automatically when Monitoring is updated.

### Additional setup/troubleshooting
#### Build and Run After Pulling Updates

git pull --ff-only updates repository files; it does not compile Java or copy
updated resources into the build output. Follow these steps to run the new version:

1. Stop any running planner instance. From a terminal at the repository root, run:

   ```sh
   git pull --ff-only
   ```

2. After a successful pull, return to IntelliJ and let it finish synchronizing
   the changed files. If pom.xml changed, reload the project from the Maven tool
   window and wait for dependency resolution to complete.
3. Select the Main Application configuration described above. Keep its working
   directory at the repository root and its existing environment variables set.
   In Run → Edit Configurations, ensure the Build before-launch task is enabled.
   If it is missing, use Modify options → Add before launch task → Build.
4. Run Main. IntelliJ builds changed code and copies updated resources before
   launching the application. If the build fails, fix the reported problem and
   run again after the build succeeds.
5. If you choose to run without a Build before-launch task, first select
   Build → Build Project and wait for it to succeed, then run Main.

A normal incremental build is sufficient; a full Rebuild Project is usually
unnecessary. Restarting the application loads the new monitoring-prompt.md from
the build output; an already-running instance keeps its previously loaded prompt.

The IntelliJ run configuration is local: .idea/ is ignored by Git. Each developer
must configure Build before launch on their own machine as described above.

#### Java and Maven

1. Install JDK 11. In IntelliJ, open File → Project Structure → Project and
   select it as the Project SDK. Let the project module inherit that SDK.
   The project's pom.xml targets Java 11.
2. Open the repository's pom.xml as a Maven project, or reload it from the
   Maven tool window if the project is already open. IntelliJ's bundled Maven
   is sufficient; allow it to download the dependencies and build plugins.
3. Maven import supplies the SQLite JDBC driver and Gson, and configures
   src/main/resources as a resources folder. The runtime classpath must include
   schema.sql and monitoring-prompt.md; the normal build copies them there.

Use Environment variables, not VM options or Program arguments. The application
reads both variables at startup and does not automatically load a .env file.

#### Local Database — Optional Location Override

SQLite runs locally through the Maven-provided JDBC driver. On first launch,
the application creates its database directory, database, and schema automatically.
The default file is .student-task-planner/planner.db relative to the working
directory. With IntelliJ's working directory set to the repository root, this
places the database inside the repository. When launching from a terminal,
run the application from the repository root as well.
The account running Java needs write access to that directory and database.

To choose another location, add this optional variable in the same IntelliJ
Environment variables editor, then restart Main:

   PLANNER_DATABASE = <absolute path to a planner.db file>

Use a filesystem path, including the filename. Enter the actual full path
without a jdbc:sqlite: prefix or a literal ~. The application creates missing
parent directories. Leave this variable unset to use the default location.

#### Desktop and Network

- Run Main in a desktop session so Swing can open its window. Leave the
  application VM options empty unless your environment requires otherwise;
  the -Djava.awt.headless=true setting in pom.xml is for tests only.
- Allow outbound HTTPS (port 443) from the Java process to:
    generativelanguage.googleapis.com — Gemini study advice
    nagerholidays.com                 — public holiday lookup
  Dependency downloads also need access to the configured Maven repositories.
- No holiday API key is configured by this project. Holiday results are cached
  in SQLite; uncached lookups and Gemini requests require network access.

The only application environment variables read at startup are GEMINI_API_KEY,
GEMINI_MODEL, and the optional PLANNER_DATABASE. No other application-specific
configuration is required for the normal IntelliJ launch.

## IntelliJ References

Maven import: https://www.jetbrains.com/help/idea/maven-support.html
Project SDK: https://www.jetbrains.com/help/idea/project-settings-and-structure.html
Run configuration: https://www.jetbrains.com/help/idea/run-debug-configuration-java-application.html
