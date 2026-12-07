# KafeCompass (404-HUNGER-NOT-DETECTED)
**Universiti Malaya Campus Cafe & Weekly Budget Advisor**
WIX1002 Fundamentals of Programming & FOP Hackathon Entry (Track 2: Campus Life & Student Services | UN SDG 2: Zero Hunger)

## Setup Instructions (Google Gemini API Key)
1. Get a free API key from [Google AI Studio](https://aistudio.google.com/apikey).
2. Copy `config.example.txt` and rename the copy to `config.txt` in the project root folder.
3. Open `config.txt` and replace the placeholder with your Gemini API key:
   ```text
   API_KEY=your_gemini_api_key_here
   ```
4. Do **not** commit `config.txt` to GitHub — it is already listed in `.gitignore`.
   Evaluator: without a key the program still runs; the AI features show a clear
   offline fallback message (AIServiceException is caught, not a crash).

## How to Run (without Docker)
1. Requirements: Java JDK 21+ (check with `java -version`).
2. Windows: double-click `run.bat`, or in a terminal:
   ```bat
   javac -d bin src\*.java
   java -cp bin src.Main
   ```
3. Open the GUI at `http://localhost:8080`.

## Demo Accounts
| Role | Username | Password |
|---|---|---|
| High Admin | `highadmin` | `umadmin2026` |
| Cafe Admin | see last two fields of each line in `data/cafes.txt` (e.g. `admin_kk10` / `kk10123`) | |
| Student | any 8-digit matric number from 25000000 to 26999999 | none |

## Data Files
| File | Purpose |
|---|---|
| `data/cafes.txt` | Campus eatery directory (reloaded on every start) |
| `data/reviews.txt` | Student reviews (reloaded on every start) |
| `data/budget_report.txt` | Generated weekly budget reports (append-only) |
| `data/ai_log.txt` | Log of every AI prompt and reply shown to users |

## Architecture
- **Backend (Java only):** `Main` (HTTP server), `CafeManager` (plain
  `CampusEatery[]` / `Review[]` arrays + counters, business rules, custom
  exceptions, file I/O), abstract `CampusEatery` with `ResidentialCafe` and
  `FacultyCafe` subclasses, `AIHelper` (Gemini API via `HttpURLConnection`),
  `ReportGenerator`, and four custom exception classes.
- **Frontend:** HTML/CSS/JavaScript in `public/`, talking to the Java backend over HTTP.
