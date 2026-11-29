# City Explorer — SDA Module 3

A console application for browsing Islamabad destinations and venues, recommending routes, and managing demo vendor listings.

## Project structure

```text
src/com/cityexplorer/
  app/        Application entry point and startup configuration
  ui/         Console menus, traveler portal, vendor portal, input support
  catalog/    Catalog loading and persistent venue-file operations
  model/      Venue, Destination, and Route entities
data/         Routes, destinations, and venues catalogs
docs/         Module implementation report
out/          Compiled Java .class files
```

## Build and run

```bash
javac -d out $(find src -name '*.java')
java -cp out com.cityexplorer.app.Main
```

Optional catalog paths:

```bash
java -cp out com.cityexplorer.app.Main data/routes.txt data/destinations.txt data/venues.txt
```

Enter `1` for the Traveler portal or `2` for the Vendor portal. Vendor changes are written to `data/venues.txt`. Enter `0` to go back or exit.
