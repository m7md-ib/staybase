# StayBase: Scenarios Behind the Diagrams

This document describes in words what the use case diagram and the activity diagram show. The scenarios come from two sources: the requirements document (“Hotel Management System”) and the project presentation (“Hotel StayBase”). Section 6 lists the rules that neither file gives and that were decided during the project.

## 1. Actors

| Actor | Role |
| --- | --- |
| User | Anyone with an account. Guest, Receptionist and Manager are all Users. |
| Guest | Books and pays for a room, asks for services during the stay, and rates it afterwards. |
| Receptionist | Books for guests, checks them in and out, takes payments, and follows orders, activities and rooms. |
| Manager | Sets up the hotel, rooms, prices, services and employees, and reads the reports. |
| Payment gateway | Outside system that charges and refunds cards. It is simulated in this project. |

## 2. Main scenario

Sara wants a double room for three nights. This is the story that the activity diagram follows.

1. Sara opens the site and searches with a check-in date, a check-out date and two guests.
2. The system shows only rooms that are free on these dates and large enough. Sara chooses one and logs in, or registers first.
3. The system calculates the price with tax and seasonal rates, and holds the room for 15 minutes.
4. Sara pays by card. The system confirms the booking and emails its number.
5. On the check-in day Sara arrives. The receptionist records the passport number and checks Sara in. The room becomes Occupied.
6. During the stay Sara orders breakfast. The receptionist prepares and delivers it, and Sara gets a notification at each step. The price goes on the bill.
7. Sara asks to leave. The receptionist opens the check-out. The system finds that the breakfast is not paid yet, so the receptionist takes the payment.
8. The system issues the invoice and marks the room Needs Cleaning.
9. Sara takes the invoice and rates the stay. The receptionist confirms the cleaning, and the room is Available again.

## 3. Use case diagram

![Use case diagram. Yellow: from the requirements document. Green: from the presentation.](../architecture/use-case-diagram.png)

## 4. Use case scenarios

### Create a reservation

**Actor:** Guest or Receptionist

**Goal:** Book a free room.

**Before:** A guest is logged in before booking. For a booking at the desk, the guest is in the guest list.

**Main steps**

1. The actor searches by check-in date, check-out date and number of guests.
2. The system shows the free rooms with their prices.
3. The actor chooses a room.
4. The system shows the total with tax and seasonal rates, and holds the room for 15 minutes.
5. The guest pays online by card.
6. The system confirms the reservation and sends an email with a unique booking number.

**Other paths**

- No free room: the system asks for other dates.
- Check-out is not after check-in, or there are too many guests for the room: the system refuses.
- The card is refused: the guest can try again while the room is held.
- No payment within 15 minutes: the booking expires and the room is free again.
- Someone else takes the room first: the system asks for another room.
- Booking at the desk: it is confirmed at once and can be paid later, before check-out.

**Result:** The reservation is Confirmed and nobody else can book the room for these nights.

**Source:** Requirements document

### Change a reservation

**Actor:** Guest or Receptionist

**Goal:** Change the dates or the room type.

**Before:** The reservation is confirmed, and check-in is at least 24 hours away.

**Main steps**

1. The actor opens the reservation and chooses new dates or another room type.
2. The system checks that a room is free.
3. The system calculates the new price and shows the difference.
4. The actor confirms.

**Other paths**

- No free room: the reservation stays as it was.
- The new price is higher: the difference is paid online, or at the desk before check-out.
- The new price is lower: the difference is refunded.
- Less than 24 hours before check-in: the system refuses the change.

**Result:** The reservation has the new dates or room, and the new price.

**Source:** Requirements document

### Cancel a reservation

**Actor:** Guest or Receptionist

**Goal:** Cancel the booking.

**Before:** The reservation is confirmed, and check-in is at least 24 hours away.

**Main steps**

1. The actor opens the reservation and asks to cancel it.
2. The system asks for confirmation.
3. The actor confirms.
4. The system cancels the reservation and frees the room.

**Other paths**

- Paid online: the system refunds the same card.
- Paid at the desk: the receptionist gives the money back and records it.
- Less than 24 hours before check-in: the system refuses the cancellation.

**Result:** The reservation is Cancelled and the room can be booked again.

**Source:** Requirements document

### Check in a guest

**Actor:** Receptionist

**Goal:** Register the arrival.

**Before:** The reservation is confirmed, and the check-in day has come.

**Main steps**

1. The receptionist opens the reservation from today’s arrivals.
2. The receptionist records the type and number of the ID or passport.
3. The system checks that the room is ready.
4. The receptionist confirms the arrival.

**Other paths**

- The room is not ready: the receptionist chooses another ready room, and the price stays the same.
- The guest does not come: from the next day the receptionist can record a no-show, without a refund.

**Result:** The reservation is Checked In and the room is Occupied. The ID number is stored encrypted.

**Source:** Requirements document

### Request room service

**Actor:** Guest, then Receptionist

**Goal:** Get food, cleaning, laundry or extra items.

**Before:** The guest is checked in and has not checked out.

**Main steps**

1. The guest opens room service, or scans the QR code of a dish.
2. The guest writes the quantities and sends the order.
3. The order appears to reception as Received. Food also appears on the kitchen page, with allergies and diet.
4. The receptionist changes it to In Progress, then to Completed.
5. The system notifies the guest at each change.

**Other paths**

- Before check-in or after check-out: ordering is not possible.
- Food and another service in one order: the system makes two orders.
- The receptionist cancels an order that is not completed: it is not charged.

**Result:** The order is Completed and its price is on the bill.

**Source:** Requirements document. QR code, kitchen page and allergies: presentation

### Book an activity

**Actor:** Guest or Receptionist

**Goal:** Take part in the gym, pool, spa or a tour.

**Before:** The guest is checked in.

**Main steps**

1. The actor opens the activities of the stay.
2. The system shows the coming sessions with prices and free places.
3. The actor chooses a session and the number of people.
4. The system books the places and adds the price to the bill.

**Other paths**

- Not enough places: the system refuses.
- The guest cancels up to 2 hours before the start, or the receptionist until the start: the price is removed.
- Later than that: the place is charged.

**Result:** The places are booked and the price is on the bill.

**Source:** Presentation

### Check out a guest

**Actor:** Receptionist

**Goal:** End the stay and issue the invoice.

**Before:** The guest is checked in.

**Main steps**

1. The receptionist opens the check-out.
2. The system shows the room nights, services, activities, tax, payments and the amount left.
3. The receptionist takes the payment, in cash or by card.
4. The receptionist confirms the check-out.
5. The system issues the invoice.

**Other paths**

- Something is unpaid, an order is open, or an activity is still to come: the system refuses and says why.
- The guest leaves early: all booked nights are charged, and the unused nights become free for others.

**Result:** The reservation is Checked Out, the invoice can be printed, and the room is Needs Cleaning.

**Source:** Requirements document. Cash and card at the desk: presentation

### Record cleaning and maintenance

**Actor:** Receptionist

**Goal:** Make a room ready again and keep its history.

**Before:** The room needs cleaning, or work was done in it.

**Main steps**

1. Housekeeping tells the receptionist that the room is clean.
2. The receptionist confirms the cleaning.
3. The system records who confirmed it and when.

**Other paths**

- A repair was done: the receptionist writes what was repaired.
- The room cannot be used: the manager takes it out of service with a reason, and it disappears from the search.

**Result:** The room is Available, and its log shows the work.

**Source:** Requirements document. Log of each room: presentation

### Other use cases

| Use case | Actor | Scenario |
| --- | --- | --- |
| Register an account | Guest | Gives a name, email, phone and password. An email or phone already in use is refused. |
| Log in and log out | User | Logs in with email or phone, and password. Five wrong passwords in a row lock the account for 15 minutes. After 15 minutes without activity the system logs the user out. |
| Reset a forgotten password | User | Asks for a link by email and chooses a new password. |
| View reservations | Guest, Receptionist, Manager | Guests see only their own. Staff see all, and filter by date, guest name and status. |
| Record preferences and allergies | Guest | Writes diet and allergies in the profile. Reception and the kitchen page show them. |
| Open the menu by QR code | Guest | Scans the code of a dish and sees its description and price. Ordering needs a login. |
| View expenses by day | Guest | Sees what each day added to the bill. The total is that of the invoice. |
| Rate the stay | Guest | After check-out, gives 1 to 5 once, with a comment if wanted. |
| Add and update guest information | Receptionist | Keeps name, ID or passport number, phone and email. |
| Record a payment at the desk | Receptionist | Records an amount in cash or by card on a booking. |
| Manage rooms | Manager | Adds and updates number, type, capacity, price and status. |
| Set hotel details and seasonal rates | Manager | Sets the hotel’s details, tax and times, and raises or lowers the price of a room type between two dates. |
| Manage services, menu and activities | Manager | Sets items, prices and descriptions, prints the QR codes, and adds activity sessions. |
| Manage employees, shifts, tasks and evaluations | Manager | Keeps job and salary, plans shifts that never overlap, gives tasks and records evaluations. |
| View reports | Manager | Chooses a period and sees bookings, occupancy, revenue, sales and the work of employees. |

## 5. Activity diagram

![Part 1: from the search to the arrival.](../architecture/activity-diagram-part1.png)

![Part 2: from the stay to the check-out.](../architecture/activity-diagram-part2.png)

### Decisions in the diagram

| Question | Yes | No |
| --- | --- | --- |
| Room available? | The guest chooses a room. | The guest searches again. |
| Payment accepted? | The booking is confirmed and the email is sent. | The guest pays again while the room is held. |
| Cancels 24 hours or more before? | The card is refunded, the room is free, and the process ends. | The guest arrives at the hotel. |
| Needs a service? | The guest orders, the receptionist delivers, and the price goes on the bill. The question then comes again. | The guest asks to leave. |
| Orders finished and bill paid? | The invoice is issued and the room needs cleaning. | The receptionist finishes the orders, takes the payment, and opens the check-out again. |

After the invoice two things happen side by side: the guest takes the invoice and rates the stay, and the receptionist confirms the cleaning. The process ends when both are done.

The diagram is simplified in two places. An activity needs no delivery: its price goes on the bill when it is booked. Rating the stay is optional.

## 6. Rules decided during the project

Neither file gives these rules. The team can change them.

- An unpaid online booking holds the room for 15 minutes.
- A booking at the desk can be paid later, before check-out.
- The 24-hour limit counts back from 2:00 PM on the check-in day.
- If the room is not ready at arrival, another ready room is given at the same price.
- A no-show gets no refund, and an early departure is charged for all booked nights.
- Guests cancel activities up to 2 hours before the start.
- The receptionist confirms the cleaning in the system for housekeeping.
