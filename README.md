# kanto-jobs-backend

## Admin QA seed data

Run this from the backend directory to create the connected Admin test records in the configured database:

```powershell
.\mvnw.cmd '-Dspring-boot.run.arguments=--app.seed.admin-demo.enabled=true' spring-boot:run
```

The seeder is disabled by default, uses generated database IDs, is safe to rerun, and refuses to write when it finds non-admin records outside its own QA seed set. It does not delete data. QA records are marked with `QA Seed - ` gig titles and `@kantojobs.test` user emails.