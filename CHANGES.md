# SkyWings fixes - what changed and how to apply

## 1. Run the database migration FIRST

Your live database was missing columns the Java code already expected
(`Passenger.email`, `Booking.seat_class`, `Booking.price_paid`), plus this
update adds 3-class flight pricing. Run once:

```
mysql -u root -p airline_system < migration_v2.sql
```

It's safe to re-run - every ALTER checks first.

## 2. A real compile-blocking bug was found and fixed

`SceneNavigator.switchScene()` was refactored at some point to swallow its
own `IOException` internally, but a dozen controllers still had
`try { SceneNavigator.switchScene(...) } catch (IOException e) { ... }`
around it. Since that method no longer *throws* `IOException`, javac
rejects those as "exception is never thrown in the body of the
corresponding try statement" - a hard compile error, not a warning.

**This means the project likely wasn't compiling at all** in its
previous state, which is consistent with almost everything on your list
(NetBeans was probably still running an old/stale build while your
source no longer built). Fixed by changing those catch blocks to
`catch (Exception e)` in:
`ManageFlightsController`, `ManagePlanesController`,
`ManageEmployeesController`, `RegistrationController`, `LoginController`,
`ManageBookingsController`, `EmployeeDashboardController`,
`BookingDetailsController`.

**Please do a clean rebuild** (NetBeans: right-click project -> Clean and
Build) rather than just Run, so old `.class` files don't linger.

## 3. Three seat classes (First / Business / Economy)

- `SeatSelectionController`: rows 1-3 = First, rows 4-6 = Business, the
  rest = Economy. Each has its own color (purple / amber / blue) and its
  own fare.
- `Flight` model now carries three fares: `price` (Economy), `priceBusiness`,
  `priceFirst`.
- `Manage Flights` (admin) now has three fare fields instead of one, and
  the flights table shows all three.

## 4. Flight scheduling validation

- Date picker greys out past dates.
- `validateInputs()` rejects a past date, and if the date is today, also
  rejects a departure time earlier than right now.
- All three fares are required and must be non-negative numbers.

## 5. Duplicate bookings / "Confirm Booking" seeming unresponsive

Root cause: `MailConfig.java` still has placeholder Gmail credentials.
Sending the confirmation email used to run synchronously on the UI
thread with no timeout, so a bad SMTP login could hang the whole app for
a long time. While it looked frozen, repeated clicks queued up and each
one created another booking once the thread freed up.

Fixed in `BookingDetailsController`:
- The Confirm button disables itself the instant it's clicked (no more
  double-submits).
- Seat availability is re-checked against the database right before
  saving (handles the "someone else just took this seat" race too).
- PDF generation + emailing now run on a background thread, so the UI
  never blocks.
- `EmailService` now sets 10s connect/read/write timeouts, so a bad
  MailConfig fails fast with a clear error instead of hanging.

**You still need to put a real Gmail address + app password in
`MailConfig.java`** for e-ticket emails to actually send - see the
comments in that file. Until then, bookings will still succeed and the
PDF ticket still saves locally; you'll just get a "couldn't send email"
note, which is expected.

## 6. Walk-in passengers no longer need a login account

`New Booking` (employee flow): Username/Password are now optional. Only
First Name, Last Name, Nationality and Passport are required. An email
field was added (optional, used for e-ticket delivery). A login account
is only created if you fill in *both* a username and a password.

## 7. "My Bookings" now shows the flight and the class

The employee "My Bookings" screen now has a Flight column (route),
a Departs column (flight date/time), a Class column, in addition to
Seat/Status/Booked On. It also uses a single joined query instead of a
lookup per row.

## 8. "Find a Flight" - price column removed

Since fares are per-class now, the flat Price column was removed from
the search results table; the fare is shown on the seat map instead
where it's actually meaningful.

## 9. Scrolling / overflow

Every screen that had no scroll container at all (Seat Selection,
Confirm Booking, New Booking, admin/employee dashboards, Fleet Report,
My Bookings, Find a Flight) is now wrapped in a transparent `ScrollPane`,
matching the pattern already used on the Login/Registration/Manage
Flights screens. Nothing gets clipped if the window is smaller than the
content.

## 10. White flash when navigating between screens

A brand-new JavaFX `Scene` is white by default until its stylesheet
paints. `SceneNavigator.applyScene()` now sets the scene's fill to the
app's dark background color immediately, so there's never a white frame
to see.

## 11. Fleet Report not opening / silent failures in general

`SceneNavigator.switchScene()` only caught `IOException` before, so any
other exception while loading a screen (which is exactly what the
compile-blocking bug in #2 caused at runtime once worked around, or any
future bug) would silently do nothing - no crash, no message, the click
just appeared to do nothing. It now catches everything and shows an
error dialog naming the screen and the exception, so a broken screen is
obvious and debuggable instead of silent.

## Known remaining gap (not touched)

Login routes passengers who register themselves to
`/airlinesystem/View/user/PassengerDashboard.fxml`, which doesn't exist
in the project - passenger self-service login currently shows a "file
not found" message. That's a bigger, separate feature (a whole
passenger-facing dashboard) - let me know if you'd like that built out
next.
