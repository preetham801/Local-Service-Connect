# Local Service Connect

Local Service Connect is a Java OOP mini-project for connecting customers with local service providers. It provides server-rendered pages for service discovery and booking, provider listing management, and basic administration.

## Problem statement

Customers often need a convenient way to find nearby professionals and request help. Local Service Connect gives customers, providers, and an administrator a simple place to browse services, manage listings, and track requests.

## Features

- Customer and service provider registration and login.
- Role-protected customer, provider, and admin pages.
- Browse categories, active service listings, and provider profiles.
- Providers can create, edit, and deactivate listings.
- Customers can submit service requests and review their request history.
- Providers can accept or reject requests, start accepted work, and mark work complete.
- Admin pages for users, providers, requests, and service categories.
- Session cookies, CSRF validation, salted password hashing, and server-side input validation.

## Roles

- **Customer:** browse services, view providers, submit requests, and track status.
- **Service Provider:** manage service listings and respond to incoming requests.
- **Admin:** view marketplace users and requests and manage categories.

## Technologies

- Java 25 (JDK)
- Java built-in `com.sun.net.httpserver.HttpServer`
- HTML5 and CSS3
- Java collections for temporary in-memory data
- No JavaScript, database, JDBC, Servlet container, framework, or external Java dependency

## OOP concepts demonstrated

- Encapsulation through private model fields and public methods.
- Abstract `User` class with `Customer`, `ServiceProvider`, and `Admin` subclasses.
- Overridden dashboard methods and runtime polymorphism through `User` references.
- The user-defined `Activatable` interface implemented by service listings and categories.
- Enums for roles and booking states.
- Constructors, access control, static/final members, and nested exception classes.
- Exception handling, synchronized state changes, and generic Java collections.

## Project structure

```text
Local-Service-Connect/
├── src/com/localservice/
│   ├── Main.java
│   ├── model/       # Users, listings, categories, requests, and enums
│   ├── security/    # Password hashing
│   ├── server/      # HttpServer routes and HTML rendering
│   ├── service/     # Authentication and marketplace rules
│   └── store/       # Thread-safe in-memory collections
├── frontend/
│   ├── index.html
│   └── css/style.css
├── documentation/
├── Dockerfile
├── .dockerignore
├── .gitignore
└── README.md
```

## Requirements

- JDK 25 for local compilation and execution.
- Docker for container build/run instructions below.

Run commands from the project root. The server reads the homepage and CSS from the relative `frontend/` directory.

## Local setup (Windows PowerShell)

Set the initial admin credentials in the current PowerShell session. Choose a unique password of at least eight characters. These values are required every time the server starts because accounts are stored only in memory.

```powershell
$env:ADMIN_EMAIL = "admin@example.test"
$env:ADMIN_PASSWORD = Read-Host "Choose the initial admin password"
$env:PORT = "8080"
$env:COOKIE_SECURE = "false"

New-Item -ItemType Directory -Force out | Out-Null
$sources = Get-ChildItem src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -d out $sources
java -cp out com.localservice.Main
```

Open <http://localhost:8080/>. `PORT` is optional locally and defaults to `8080`. `COOKIE_SECURE=false` allows the session cookie to work over local HTTP; use `true` when the public site is served over HTTPS.

The admin account is created at startup from `ADMIN_EMAIL` and `ADMIN_PASSWORD`. There is no built-in default credential. Do not commit passwords or a populated `.env` file.

## Docker

Create a local `.env` file (ignored by Git and Docker build context) with credentials chosen for your machine:

```text
ADMIN_EMAIL=admin@example.test
ADMIN_PASSWORD=replace-with-a-unique-password
COOKIE_SECURE=false
```

Replace the placeholder password before running. Build and start the container from the project root:

```powershell
docker build -t local-service-connect .
docker run --rm -p 8080:10000 --env-file .env local-service-connect
```

Open <http://localhost:8080/>. The container listens on port `10000` by default. The application honors `PORT` if the container runtime supplies a different port. Credentials are supplied at container runtime and are not copied into the image.

## Render deployment

1. Publish the project to a GitHub repository after reviewing the ignore files and ensuring no real credentials are committed.
2. In Render, create a **Web Service** from the repository and select the Docker runtime.
3. Add `ADMIN_EMAIL` and a unique `ADMIN_PASSWORD` in the service's Environment settings. Do not put either value in the Dockerfile or Docker build arguments.
4. Set `COOKIE_SECURE=true`. Render supplies `PORT` for a web service; the application binds to `0.0.0.0` and uses that port (Render's default is `10000`).
5. Deploy and check the service logs and the public URL.

See [Render Web Services](https://render.com/docs/web-services) and [Render Docker](https://render.com/docs/docker) for current platform settings.

## Storage and security limitations

- Users, sessions, categories, listings, and requests are held in memory. They are lost on process restart or redeploy, and separate instances do not share state.
- This project does not include persistent storage, account recovery, rate limiting, operational monitoring, or a production security review. It is an academic demonstration and should not be treated as production-ready.
- Passwords are salted and hashed with Java's PBKDF2 APIs. Admin credentials must be provided through runtime environment variables.
- The `COOKIE_SECURE` setting must match how users reach the site. Set it to `true` for HTTPS; keep it `false` only for local HTTP development.

## License

No license has been selected yet. Until a license is added, do not assume that others have permission to reuse, modify, or redistribute this project.
