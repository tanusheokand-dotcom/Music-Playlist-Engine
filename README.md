# Music Playlist Engine

A full-stack **Java Servlet + HTML5/CSS3/Vanilla JS** music streaming and playlist management web application powered by **Apache Tomcat 10.1**, **Java 17+ (`HttpClient`)**, **Gson**, and the official **Apple iTunes Search API**.

> **Important In-Memory Data Rule:**
> This project intentionally uses **no database, no JDBC, no MySQL, and no Maven**. All users, saved song libraries, playlists, and playback histories are stored in **in-memory Java Collections** (`ConcurrentHashMap`, `ArrayList`, `LinkedList`, `Queue`, `Deque`, `Stack`). Therefore, **all user accounts, libraries, and playlists reset whenever the Apache Tomcat server restarts.**

---

## Project Architecture

```text
Music Engine/
├── src/com/musicplaylist/
│   ├── api/MusicApiService.java        # Java HttpClient + Gson integration with iTunes Search API
│   ├── exception/MusicException.java   # Custom checked domain & HTTP exception
│   ├── model/
│   │   ├── MediaItem.java              # Abstract media base class (OOP abstraction/inheritance)
│   │   ├── Song.java                   # Song model + Comparators (title, artist, duration)
│   │   ├── User.java                   # User model
│   │   ├── Playlist.java               # LinkedList-backed playlist with Iterator removal & reordering
│   │   └── MusicPlayer.java            # Queue (upcoming), Deque (history), Stack (recently played)
│   ├── service/
│   │   ├── UserService.java            # PBKDF2WithHmacSHA256 password hashing & user validation
│   │   ├── MusicLibraryService.java    # ArrayList library & per-user MusicPlayer management
│   │   └── PlaylistService.java        # Per-user isolated playlist CRUD & ownership checks
│   ├── servlet/
│   │   ├── AuthFilter.java             # Session protection for private pages & /api/* endpoints
│   │   ├── RegisterServlet.java        # POST /api/register
│   │   ├── LoginServlet.java           # POST /api/login & GET /api/login
│   │   ├── LogoutServlet.java          # POST /api/logout
│   │   ├── MusicServlet.java           # /api/songs/* (search, feed, library, recent, play)
│   │   └── PlaylistServlet.java        # /api/playlists/* (CRUD, add/remove/reorder songs)
│   └── util/JsonUtil.java              # Gson serialization & HTTP JSON response helpers
├── web/
│   ├── css/style.css                   # Responsive dark-charcoal + electric-violet UI
│   ├── js/                             # Vanilla JS Fetch API + HTML5 Audio player
│   ├── images/
│   ├── index.html, login.html, register.html
│   ├── dashboard.html, search.html, library.html, playlists.html
│   └── WEB-INF/
│       ├── web.xml                     # Jakarta EE 6.0 deployment descriptor
│       ├── classes/                    # Compiled .class files
│       └── lib/                        # gson-*.jar
└── lib/                                # Compile-time JARs (gson & jakarta.servlet-api)
```

---

## 1. Required Java Version

- **Java 17 or later** (tested with JDK 26.0.2; uses `java.net.http.HttpClient`).
- Verify in PowerShell:
```powershell
& "C:\Program Files\Java\jdk-26.0.2\bin\javac.exe" -version
```

## 2. Install & Configure Apache Tomcat 10.1

1. Download **Apache Tomcat 10.1** (64-bit Windows zip) from [https://tomcat.apache.org/download-10.cgi](https://tomcat.apache.org/download-10.cgi).
2. Extract it to a clean folder such as `C:\apache-tomcat-10.1`.
3. Set `CATALINA_HOME` (for your current PowerShell session or System Environment Variables):
```powershell
$env:CATALINA_HOME = "C:\apache-tomcat-10.1"
```

## 3. Recommended VS Code Extensions

Install these extensions in VS Code:
- **Extension Pack for Java** (`vscjava.vscode-java-pack`)
- **Community Server Connectors** (`redhat.vscode-community-server-connector`) *(optional, for starting Tomcat inside VS Code)*
- **Live Server** is **not** needed because Tomcat serves both the frontend and Java Servlets.

## 4. Add Gson Manually

1. Download `gson-2.11.0.jar` (or newer 2.10+) from Maven Central:
   `https://repo1.maven.org/maven2/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar`
2. Place `gson-2.11.0.jar` inside **both**:
   - `lib\gson-2.11.0.jar`
   - `web\WEB-INF\lib\gson-2.11.0.jar`
3. Tomcat 10.1 provides `servlet-api.jar` automatically at `$env:CATALINA_HOME\lib\servlet-api.jar` for compilation (do **not** copy `servlet-api.jar` into `web\WEB-INF\lib\`).

## 5. Compile the Java Source Files (Windows PowerShell)

From the `c:\Users\Tanu\Desktop\java project` directory:

```powershell
$javac = "C:\Program Files\Java\jdk-26.0.2\bin\javac.exe"
$classpath = "web\WEB-INF\lib\*;C:\apache-tomcat-10.1\lib\servlet-api.jar"
$sources = Get-ChildItem -Path "src" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }

New-Item -ItemType Directory -Force -Path "web\WEB-INF\classes" | Out-Null
& $javac -encoding UTF-8 -cp $classpath -d "web\WEB-INF\classes" $sources
```

## 6. Deploy the Application to Tomcat 10.1

Copy the `web` folder contents into Tomcat's `webapps\music-engine` folder:

```powershell
$dest = "C:\apache-tomcat-10.1\webapps\music-engine"
if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
Copy-Item -Path "web" -Destination $dest -Recurse
```

## 7. Start the Tomcat Server

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-26.0.2"
& "C:\apache-tomcat-10.1\bin\startup.bat"
```

To stop the server later:
```powershell
& "C:\apache-tomcat-10.1\bin\shutdown.bat"
```

## 8. Browser URL

Open your browser and visit:

`http://localhost:8080/music-engine/`

## 9. How to Test Key Workflows

1. **Register & Login:** Click **Create Free Account**, enter a username (3-24 alphanumeric/underscore chars), valid email, and password (6+ chars). You are logged into your private dashboard.
2. **Search Real Songs:** Open **Search Music**, search `"Arijit Singh"` or `"The Weeknd"`, and inspect live results fetched by Java's `HttpClient` from the Apple iTunes Search API.
3. **Play Previews:** Click the purple play button on any track card. Tracks without a `previewUrl` display `"No Preview"` and never falsely appear as playing.
4. **Music Library:** Click the bookmark icon on tracks to save them to **My Library**, then filter, sort by title/artist/duration, or remove tracks.
5. **Playlists:** Open **My Playlists**, create a playlist, rename it, add songs, reorder songs with the up/down arrows or drag-and-drop, and click **Play Playlist**.
6. **Logout Security:** Click **Logout** in the sidebar, then try visiting `http://localhost:8080/music-engine/dashboard.html` directly — `AuthFilter` redirects you back to `login.html`.

## 10. Common Errors & Solutions

| Error | Cause | Fix |
|---|---|---|
| `package jakarta.servlet.http does not exist` | Missing Tomcat `servlet-api.jar` on `-cp` | Verify `C:\apache-tomcat-10.1\lib\servlet-api.jar` is included in `-cp` when running `javac` |
| `ClassNotFoundException: com.google.gson.Gson` | Gson JAR missing from `WEB-INF\lib` | Copy `gson-2.11.0.jar` into `web\WEB-INF\lib\` and re-deploy |
| `HTTP 404` on `/music-engine/` | Folder not copied to Tomcat `webapps` or Tomcat not started | Re-run the `Copy-Item` deployment step and check `logs\catalina.out` |
| `Unable to connect to the iTunes Search API` | Offline / firewall blocking `itunes.apple.com` | Ensure internet access is active on the machine running Tomcat |
| Data disappeared after restart | Expected behavior (in-memory Java Collections) | Register again or keep Tomcat running while testing |
