# Approved decisions

These decisions are approved for the Smart Inventory rebuild. Do not change them during implementation without a new explicit decision.

1. Fresh database: the application uses a new `smart_inventory` database. Do not import or modify the old `mydb` database.
2. Return conditions are separate: `GOOD`, `NEEDS_REPAIR`, `UNREPAIRABLE`, and `EXEMPTION`.
3. No separate branch stock management in v1. Transfers reduce central warehouse stock only. Branch offices do not hold stock.
4. Calendar year only. Do not add Nepali fiscal-year logic.
5. Spring MVC, not WebFlux.
6. The access token stays in memory on the client. The refresh token is sent only in an HttpOnly cookie. Do not store either token in `localStorage` or `sessionStorage`.
