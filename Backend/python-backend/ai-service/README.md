# Resolve360 AI Microservice

Independent Python FastAPI + Google Gemini microservice for the **Resolve360 Student Support Request Management System**.

## Architecture

- **Main Backend**: Spring Boot (`Backend/resolve360-backend`) communicates with this service over HTTP REST (`POST http://localhost:8000/ai/analyze`).
- **AI Microservice**: FastAPI (`Backend/python-backend/ai-service`) handles prompt orchestration, Gemini API calls via `google-genai`, structured JSON validation, and escalation risk analysis.

## Project Structure

```text
Backend/python-backend/ai-service/
├── app/
│   ├── __init__.py
│   ├── main.py
│   ├── core/
│   │   ├── __init__.py
│   │   └── config.py
│   ├── routes/
│   │   ├── __init__.py
│   │   └── ai_routes.py
│   ├── schemas/
│   │   ├── __init__.py
│   │   └── ai_schema.py
│   └── services/
│       ├── __init__.py
│       └── gemini_service.py
├── tests/
│   ├── __init__.py
│   └── test_ai_service.py
├── requirements.txt
├── .env.example
├── .gitignore
└── README.md
```

## Setup & Execution

1. Navigate to the service directory:

   ```bash
   cd Backend/python-backend/ai-service
   ```

2. Create and activate the virtual environment:

   ```bash
   python -m venv venv
   ```

   Windows:

   ```bash
   venv\Scripts\activate
   ```

   macOS/Linux:

   ```bash
   source venv/bin/activate
   ```

3. Install dependencies:

   ```bash
   pip install -r requirements.txt
   ```

4. Configure environment variables:

   Copy `.env.example` to `.env` and set your Gemini API key and supported model:

   ```env
   GEMINI_API_KEY=your_gemini_api_key
   GEMINI_MODEL=gemini-3.5-flash-lite
   ```

5. Run the service:

   ```bash
   uvicorn app.main:app --reload --port 8000
   ```

6. Open Swagger UI:

   - `http://localhost:8000/docs`

## API Endpoints

- `GET /health` — Service status and configuration readiness check.
- `POST /ai/analyze` — Full request analysis (compatible with Spring Boot `AIServiceImpl.analyzeRequest`).
- `POST /ai/triage` — Structured triage classification and department recommendation.
- `POST /ai/risk-analysis` — Risk severity and human-staff escalation recommendation.

### Example `/ai/analyze` Request

```json
{
  "request_text": "I cannot access my examination hall ticket."
}
```

You can also pass an optional `departments` array so recommendations are strictly constrained to existing departments from the main backend:

```json
{
  "request_text": "I cannot access my examination hall ticket.",
  "departments": ["Examination Cell", "IT Support", "Accounts & Fees"]
}
```

### Example `/ai/analyze` Response

```json
{
  "category": "EXAMINATION",
  "priority": "HIGH",
  "urgency": "HIGH",
  "summary": "Student cannot access the examination hall ticket.",
  "suggested_department": "Examination Cell",
  "reason": "The issue directly affects examination access.",
  "risk_level": "HIGH",
  "escalation_required": true
}
```

## Running Tests

```bash
pytest
```
