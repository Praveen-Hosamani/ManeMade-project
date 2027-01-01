# ManeMade Project

A full-stack application with React JS, Spring Boot, and PostgreSQL.

## Structure
- `frontend/`: React JS application (Vite)
- `backend/`: Spring Boot application (Maven)

## Getting Started

### Frontend
1. Navigate to `frontend/`
2. Run `npm install`
3. Run `npm run dev`

### Backend
1. Navigate to `backend/`
2. Configure `src/main/resources/application.properties`
3. Run with Maven or your IDE.

### Seller Applications
Seller registration requests are stored as pending until an Admin approves them. Before starting the backend, set `ADMIN_APPROVAL_PASSWORD` in its environment; Admin login and seller-application review fail closed when this value is not configured. Do not commit the password to the repository.

Seller registration requires a password of at least 8 characters. Seller passwords are BCrypt-hashed before storage; only Admin-approved, active seller applications can use Seller Login. The Admin seller-applications view provides a one-time password setup action for previously approved sellers whose legacy records do not yet have password hashes.

In PowerShell, set it for the current terminal before starting the backend:

```powershell
$env:ADMIN_APPROVAL_PASSWORD = "<your-admin-approval-password>"
```

If it is already saved in your Windows user environment, start the backend with `.\run-backend.ps1` from the `backend/` directory; the script imports it into the backend process. An IDE-launched backend must be restarted from an environment that contains the variable.