# ATLASWAY

- `index.html` — complete frontend (open directly, or deploy to Vercel; Framework Preset: Other, no build command)
- `backend-python/` — FastAPI + SQLAlchemy + SQLite: `pip install -r requirements.txt` then `uvicorn main:app --reload` (docs at /docs)
- `backend-java/` — Spring Boot 3 + JPA (H2): `mvn spring-boot:run` (port 8080)

The frontend currently runs standalone on localStorage and is not yet wired to either API.
