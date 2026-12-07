# StoneFlamePath

Journey planner and delay-alert system for Petaling Jaya, Selangor.
Group Two, CSC61204 Software Construction (SDG 11, Target 11.2).

StoneFlamePath is a Java Swing desktop application. A passenger enters a start
and a destination, and the app ranks journeys as **Fastest**, **Cheapest**,
**Fewest transfers** or **Step-free**. Control room staff log delays on a route,
and every commuter subscribed to that route is told straight away.

Repository: https://github.com/LukeGaisan/SC_G_Assignment_Group2

## 1. Requirements

- Java 17 or newer (check with `java -version`)
- An internet connection for place-name search (Nominatim). Planning between
  stop names works offline.

## 2. Run the application

Put `executable-StoneFlamePath.jar` in any folder, then run:

```
java -jar executable-stoneflamepath.jar
```

On Windows you can also double-click the jar. The window opens with four tabs:
Plan Journey, Delay Alerts, Delay Log and Staff Panel.

Or

1. Open your **Terminal** (macOS/Linux) or **Command Prompt / PowerShell** (Windows).
2. Navigate to the folder where `executable-stoneflamepath.jar` is saved. For example:
   ```bash
   cd path/to/folder
   ```
3. Run the application using the following command:
   ```bash
   java -jar executable-stomeflamepath.jar
   ```

## 3. Try the main features

1. **Plan a journey.** In *Plan Journey*, pick `SS2 Hub` as From and `Amcorp Mall`
   as To, choose *Fastest* and click **Plan journey**. Try the other ranking modes.
2. **Search by place name.** Type a place that is not a stop (for example
   `Amcorp Mall`). The app calls Nominatim and uses the nearest stop within 5 km.
3. **Receive a delay alert.** In *Delay Alerts*, choose a route and click
   **Subscribe**. In *Staff Panel*, log a delay (whole minutes, at least 1, with a
   reason) on the same route. The alert appears in *Delay Alerts* and *Delay Log*.
4. **Offline behaviour.** Turn the network off and plan between two stop names:
   it still works. A place name searched earlier reuses its last known location.
   A new place name shows a friendly message, never a stack trace.

The demo network has 22 stops and 4 invented routes.

## 4. Build from source

Requires Java 17+ and Maven.

```
git clone https://github.com/LukeGaisan/SC_G_Assignment_Group2.git
cd SC_G_Assignment_Group2
mvn clean package
java -jar target/executable-stoneflamepath.jar
```

## 5. Run the tests

```
mvn test
```

The suite has 59 JUnit 5 test methods (79 test runs). It needs no network.

One test, `KnownLimitationTest.plan_stepFreeJourneyWithLiftOutage_excludesJourney`,
fails on purpose to document a known limitation: step-free data is only as
current as what staff enter. It is excluded from the normal build so GitHub
Actions stays green. To run it:

```
mvn test -Pshow-limitation
```

## 6. Code structure

| Package | Purpose |
| --- | --- |
| `model` | Domain classes: TransitNetwork, Stop, Route, Journey, Leg, Disruption, Coordinate |
| `planning` | Strategy pattern: JourneyPlanner and the four ranking strategies |
| `alerts` | Observer pattern: DisruptionService, DelayObserver, Commuter, OperationsDashboard |

The Swing screens (PlannerFrame and its panels) talk to the services only
through PlannerController (MVC).

## 7. Troubleshooting

- **"Unable to access jarfile"**: run the command from the folder that contains
  the jar, or give the full path to it.
- **Unsupported class version error**: your Java is older than 17. Install a
  newer JDK.
- **"The map service is not available right now"**: Nominatim cannot be
  reached. Check your connection, or use stop names, which never need the API.

## 8. Team

Cheong Di Shen, Tang Yan Rong, Shai Horng Yi, Clarence Tiah Yu Jian,
Matthew Luke Gaisan, Jude Bernard Gaisan.