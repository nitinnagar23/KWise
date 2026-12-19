# Customer Profile Guidelines

Applies to the screen opened from Ledger > Customers, and its three tabs: **Khata**, **Bills** and **Repayments**.

## 1. Purpose

Answer three questions quickly:

1. How much does this customer owe?
2. When did they promise to pay?
3. What is the fastest way to collect or bill them?

Everything else stays one tap away.

## 2. Structure

The header and summary card stay the same on all three tabs. Only the content under the tabs changes.

```
[<]  Customer name                [Call] [WhatsApp] [Edit]
     S/o Father · Village

+---------------------------------------------+
| (icon) ₹Amount                              |
| Promise date line                           |
+---------------------------------------------+
  Details  >

  Khata | Bills | Repayments
  ...tab content...

[ Collect udhari ]  [ New bill ]   (pinned)
```

## 3. Header

- Title: full name in title case.
- Subtitle: relation prefix (S/o, W/o, D/o, C/o) and village. Skip any part that is missing. Do not use "Customer account".
- Actions: Call, WhatsApp, Edit.
- If no mobile number exists, show **Add phone** in place of Call and WhatsApp, because reminders need a number.
- Avatar: one colour for every customer, small (36-40 dp).
- Keep the header compact when the page scrolls.

## 4. Summary card

- Show the status icon and the outstanding amount on one line.

| Status  | Icon              | Amount |
|---------|-------------------|--------|
| Overdue | Red warning       | Red    |
| Due     | Amber clock       | Dark   |
| Clear   | Green check       | Grey   |

- Do not add tags such as "10d". Collections shows how late someone is.
- Promise date line:
  - Udhari with a date: "Promised 15 Dec". Past the date, change to "Overdue 1 day" in red.
  - Udhari with no date: "No date set" with a **Set date** button.
  - No udhari: hide the line completely. Clear any old promise date automatically when the balance reaches ₹0.
- Credit-limit bar: show it only when the balance is above ₹0.
- Honour the eye toggle for masked amounts.
- The amount shown here must match Ledger and Collections.

## 5. Details section

Collapsed by default, under the summary card. Contains:

- Mobile number
- Village / area
- Credit limit and auto-block setting
- Trust score (tap to see how it is calculated)

Do not let this section push the ledger off screen.

## 6. Pinned actions

- **Collect udhari** (primary) and **New bill** (secondary), pinned at the bottom of every tab.
- Do not repeat them inside the summary card.
- If the balance is ₹0, Collect udhari stays visible but disabled, with a line explaining why.

## 7. Khata tab

- One row per event, newest first. Show the date with the year.
- Row text:
  - Udhari bill: "Added ₹300 · Bill 1005"
  - Repayment: "Received ₹450 · UPI"
  - Paid bill: "₹300 · Paid by UPI", or hide paid bills here and show only udhari and repayments.
- Right side: the running balance.
- Use "Added" and "Received" instead of +/- signs.
- Every row opens its bill or receipt.
- Keep a **Statement** link at the top.

## 8. Bills tab

- Filters with counts: All, Udhari, Paid.
- Show the Billed / Received / Due card only when Due is above ₹0. Otherwise use a one-line summary.
- Group by month, with the month total beside each heading.
- Bill card: bill number, date and time, item names (one line, truncated), amount, and status.
- Status labels: Paid, Udhari, Cleared (for udhari collected later).
- Tapping a card opens the bill.

## 9. Repayments tab

- If udhari exists: show the promise card with the date and **Change date**.
- If there is no udhari: hide the promise card. Do not show "Not set".
- List payments grouped by month. Each shows amount, method, date and time.
- Show what each payment cleared by number and date, for example "Cleared #1005 (29 Nov) and #1001 (5 Dec)".
- Label the share icon "Share receipt".
- Empty state: "No payments yet" with a **Collect udhari** action.

## 10. Consistency rules

- Payment methods: use the same names everywhere (Cash, UPI). Do not mix Online and UPI.
- Time: 12-hour with AM/PM, for example 7:12 AM. Dates: "5 Dec", with the year shown when it is not the current one.
- Amounts: ₹ with Indian digit grouping, and the same number on every screen.
- Chips and tabs: one style across the whole app.
- Settled status label: **Settled** in lists, **Clear** only on the profile card if it fits.

## 11. Accessibility

- Status needs both an icon shape and a colour. Give every icon a screen-reader label.
- Tap targets at least 48 dp.
- Long names and addresses wrap to a second line. Do not cut them off.
- Layout must hold up with large system fonts.

## 12. Acceptance checklist

- [ ] Header, summary card and pinned buttons look the same on all three tabs.
- [ ] No Details data is visible until the section is opened.
- [ ] Promise date is hidden or cleared when the balance is ₹0.
- [ ] Overdue state appears after the promise date passes.
- [ ] Credit-limit bar appears only when udhari exists.
- [ ] Every Khata, Bills and Repayments row opens its details.
- [ ] Repayments show exactly which bills they cleared.
- [ ] Amounts match Ledger and Collections.
- [ ] Avatar colour is identical for every customer.
