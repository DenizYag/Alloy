# Alloy

[![Build](https://github.com/DenizYag/Alloy/actions/workflows/build.yml/badge.svg)](https://github.com/DenizYag/Alloy/actions/workflows/build.yml)

Alloy is a personal organizer for student life, built as a Windows desktop app. It started as a study planner and grew from there: today it covers university, work, career, money and everyday habits in one place, with one calendar that ties them together. Everything is stored on your own computer, no account needed.

![Overview](docs/media/overview.gif)

## What it does

**Study**
- Plans modules per semester and shows how many credits are still open.
- Tracks exam attempts, grades and the weighted overall grade.
- Forecasts the final grade, with a target-grade calculator and a what-if view.
- Checks prerequisites and blocks plans that cannot work.
- Builds a study plan from the credits, the exam dates and your free time.

**Planning**
- Calendar with month, week and day views, recurring events and deadlines.
- Exams appear in the calendar automatically.
- Study timer, notes and a semester planner.
- Quick search (Ctrl+K) and quick entry (Ctrl+N).

**Work**
- Job profiles with hourly pay or a monthly salary.
- Shifts with status, monthly statistics and open amounts from earlier months.
- Hours account with target hours, actual hours and balance.
- Warnings for mini-job and working-student limits.

**Career**
- Applications on a board from saved to offer, with deadlines and interview dates.
- An application goal and a profile with level and achievements.

**Lifestyle**
- Habits with a heat map and a daily view.
- Goals, weight, sleep and training logs.
- Weekly review and a yearly summary.

**Finance**
- Income and expenses by category, with budgets per category.
- Fixed costs and contracts with their cancellation dates.
- Wish list with price history. Name and price are read from the product link.
- Net income estimate and tax figures per year.

**Import**
- Grades and modules from the university portal, calendars (.ics), flashcards (Anki), bank statements (CSV) and fitness data.

### Screens

![Grades and forecast](docs/media/grades.gif)

*Grades: exam overview, target grade, what-if and weightings.*

![Calendar](docs/media/calendar.gif)

*Calendar: month, week and entry list, and the dialog for an exam date.*

![Work](docs/media/work.gif)

*Work: overview, hours account, shifts and job profiles.*

![Finance](docs/media/finance.gif)

*Finance: income and expenses, analysis, wish list and contracts.*

## Privacy

- All data is stored locally in an H2 database in the `data` folder next to the app.
- There is no account and no login.
- The app contacts the internet in two cases only: the optional price lookup for wish-list links, and the map tiles from `tile.openstreetmap.org` when a map is shown.
- Nothing else is sent anywhere.

## Language

The interface is available in German and English. Switch it in the options. The change applies after a restart.

## Install

Windows only. Java is not needed, the release contains its own runtime.

1. Download the latest ZIP from the [Releases](https://github.com/DenizYag/Alloy/releases) page.
2. Extract it to any folder.
3. Start `Alloy.exe`.

## Build from source

Requirements: JDK 21 and Maven 3.9 or newer. JavaFX comes in as a Maven dependency.

```
mvn package           # builds target/studienplaner-<version>.jar
mvn test              # runs all tests
mvn test -Pschnell    # runs all tests except the UI tests
tools\exe-bauen.cmd   # builds Alloy\Alloy.exe with jpackage (Windows, needs a JDK 21 with jpackage)
```

`tools\tests.cmd` runs the tests and prints only a summary line, the duration and the failing test classes. The full output goes to `target\testlauf.txt`. Arguments are passed on to Maven, for example `tools\tests.cmd -Pschnell`.

## Tech stack

- Java 21, Maven
- JavaFX 21 for the interface
- Spring Boot 3.5 with Spring Data JPA, used for the database only (no web server)
- H2 database in file mode
- Apache PDFBox for reading PDF files
- JUnit 5 for tests
- jpackage and jlink for the Windows build

## Project structure

```
src/main/java/de/studienplaner/
  model/        JPA entities
  repository/   Spring Data repositories
  service/      Rules, calculations and all user-facing texts
  ui/           JavaFX views; calls services only, never repositories
src/test/       Tests, same package layout as src/main
tools/          Build scripts
docs/           Documentation and media
```

## Tests

The project has about 3,600 tests (counted as `@Test` annotations in `src/test`). Tests that use the database run against a temporary directory, never against `data`. The GitHub workflow runs the suite without the UI tests on every push.

## License

All rights reserved. The source is published for viewing only. See [LICENSE](LICENSE).

## Third-party software

Alloy uses the libraries below. Each keeps its own license.

| Library | License |
|---------|---------|
| Spring Boot (data-jpa, validation) | Apache License 2.0 |
| Hibernate ORM and Hibernate Validator | Apache License 2.0 |
| Jackson Databind | Apache License 2.0 |
| Apache PDFBox | Apache License 2.0 |
| OpenJFX (javafx-controls) | GPL 2.0 with Classpath Exception |
| H2 Database | MPL 2.0 or EPL 1.0 |

JUnit and the Spring Boot test starter are used for tests only and are not part of the release.
