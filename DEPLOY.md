# Deploying DietRx on Railway

Files here go in your repo root (the folder that contains backend/ and frontend/), same paths as in this zip.
The Java and Docker parts were written without being able to compile or build here, so read the first deploy log.

1. Push to GitHub:  git add .  /  git commit -m "Deploy setup"  /  git push -u origin main
2. Railway: your project already has a Postgres service. Add a service: New > GitHub Repo > DietRx.
   It builds the Dockerfile in the repo root.
3. Backend service > Variables. Add these five, using "Add Reference" and your Postgres service's name:
       PGHOST=${{Postgres.PGHOST}}   PGPORT=${{Postgres.PGPORT}}   PGUSER=${{Postgres.PGUSER}}
       PGPASSWORD=${{Postgres.PGPASSWORD}}   PGDATABASE=${{Postgres.PGDATABASE}}
4. Backend service > Settings > Networking > Generate Domain.
5. Wait for "Started DietRxApplication" in the deploy logs. Flyway creates the tables on that first start.
6. Load the data from your laptop, once, through the Postgres service's public URL (DATABASE_PUBLIC_URL):
       py importer\import_foodb_ctd.py --dir "C:\path\to\foodb_2020_04_07_csv" --dsn "<DATABASE_PUBLIC_URL>" --reset --linked-only
7. Open the generated domain.
