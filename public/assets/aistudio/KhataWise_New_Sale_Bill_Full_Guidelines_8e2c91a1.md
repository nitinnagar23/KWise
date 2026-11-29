# KhataWise New Sale Bill: Full Guidelines

Version 1.0 · Dark and Light themes · Uses the Color Palette Guidelines and Component Design Guidelines (v2.1)

---

## 1. Purpose and Principles

The New Sale Bill is the most used flow in the app. A shopkeeper makes dozens of bills a day, often one-handed, in bright light, with a customer waiting.

1. **Speed first.** Common sales take few taps: pick customer, tap items, save. Everything optional is collapsed.
2. **Money is always visible.** The running total, what is paid, and what goes to udhari are visible whenever they matter.
3. **Protect against mistakes.** Zero prices, zero stock, a second tap on Save, and an over-limit customer are all caught before the bill is saved.
4. **Identify customers by father's name and village.** Many customers share a first name, so "S/o" and village appear everywhere a customer appears.
5. **Use the shop's own rates.** Units and prices come from Today's Rates. They can be overridden for one bill only.
6. **One solid green action per screen.** It is always the step that moves the bill forward.

---

## 2. Flow Overview

| Step | Screen | Purpose |
| --- | --- | --- |
| 1 | New sale bill | Pick the customer type, see the bill, add items, see totals |
| 2 | Select customer (sheet) | Find a customer by name, father's name, village or phone |
| 3 | Add items (sheet) | Find items and add them with price and stock visible |
| 4 | Edit item line (sheet) | Change unit, quantity, price or discount for one line |
| 5 | Review and pay | Add extra charges, choose payment, see balance due, save |
| 6 | Saved | Undo snackbar, then share the bill |

Add customer (name, father's name, mobile, village, credit limit) is an existing screen and is unchanged.

---

## 3. Screen 1: New Sale Bill

### Header

- Back button, title "New sale bill", subtitle `Bill #240 · 29 Nov 2026`, and a voice (mic) button.
- The bill number and date are tappable to edit. They replace the old "Now ✎" chip.
- Mic follows the states in the Component Guidelines (idle, listening, processing, retry).

### Customer card

- Label "CUSTOMER" with a "+ New customer" text action.
- Segmented control: **Walk-in Cash | Customer**. The selected segment is neutral (Selected surface, strong border), never solid green.
- With Customer selected and a customer chosen, show a row: avatar initials in wheat gold, name, `S/o father · Village`, the amount owed on the right and a status pill.
- Only an overdue amount is ruby. Other states use the normal text color.
- If the customer has a balance, show the credit guard line below the row in terracotta: "Credit guard: this bill's due will be added to the overdue amount."
- Tapping the customer row or search opens the Select customer sheet.

### Bill items card

- Header "BILL ITEMS · 2" with the hint "Tap unit to change".
- Each line:
  - Item name (wraps to two lines, never truncated) and the line total on the right.
  - Below: a unit chip (for example `Bag · 50 kg ▾`) and a stepper.
  - Stepper: minus, tappable number, plus. Buttons are 44px. The number can be typed.
  - Tapping the line opens the Edit item line sheet.
- A full-width secondary button "Add items" with a + icon sits at the bottom of the card.
- Empty state: "No items yet. Tap Add items or use voice." with the Add items button.

### Footer (sticky)

- Three columns: **TOTAL**, **PAID** (editable field), **DUE · UDHARI**.
- Total and Due are normal text color. Due is not colored, because it is not overdue.
- Primary button: "Save & Share Bill". Disabled until there is at least one item and, for a customer bill, a customer.
- The footer sticks to the bottom and never covers content. The card list scrolls above it.

---

## 4. Select Customer (Sheet)

Opens when the customer search is tapped. Triggered from Screen 1 and from the Review screen.

| Element | Rule |
| --- | --- |
| Sheet | 24px top radius, drag handle, dimmed bill behind |
| Title | "Select customer" with a close button (44px) |
| Search | 52px, focused on open (green border plus soft ring). Placeholder: "Search name, father, village, phone…". Searches all four fields |
| Village chips | Below the search: `All · 4`, then one chip per village with its count (`Gohra · 3`, `Aaghapur · 1`). The row scrolls sideways. Selected chip is a green tint. Chips are 40px tall |
| Count line | "4 customers · A–Z" in secondary text |
| New customer row | First row in the list. Dashed outline, plus icon, "New customer" and a chevron. Opens Add customer |
| Customer rows | Same row as the Ledger: avatar, name, `S/o father · Village`, amount and status pill (Clear, Has Udhari, Overdue) |

**Behavior**

- Tapping a village chip filters the list immediately. Typing in search filters within the selected chip.
- Tapping a row selects the customer and returns to the bill. The credit guard line appears if the customer has a balance.
- Sort is A to Z by default. Recently used customers may be sorted first once there is enough history (open question).
- Overdue amounts are ruby. Has Udhari amounts are normal text. Clear is muted.

---

## 5. Add Items (Sheet)

| Element | Rule |
| --- | --- |
| Sheet | 24px top radius, drag handle |
| Title | "Add items" with a close button |
| Search | "Search item name…", 52px |
| Chips | All, Loose grain, Bagged, Out of stock |
| Item row | Name (wraps), a sub line with price and stock, and an action on the right |
| Action: not in bill | Secondary "Add" button with a + icon (44px) |
| Action: in bill | Stepper (minus, number, plus) |
| Bottom bar | Item count and running total on the left, primary "Done" on the right |

**Row sub line**

- Items already in the bill show the chosen unit and price, for example `Bag · 50 kg · ₹2,000`.
- Items not in the bill show stock and price, for example `Stock 8` or `₹870`.
- **Price is ₹0 or missing:** show a terracotta "Set price" pill. Tapping Add opens the Edit item line sheet with the price field focused. An item with no price is never added silently.
- **Stock is 0:** show a terracotta "Out of stock · 0" pill. The item can still be added, because stock records can lag behind real stock. A short confirmation line appears: "Stock is 0. Sell anyway?" (see section 10).
- Show nothing for in-stock items. Tags are for exceptions only.

---

## 6. Edit Item Line (Sheet)

Opens by tapping a bill line, or from "Set price" in Add items.

| Section | Content |
| --- | --- |
| Title | Item name (wraps), close button |
| Unit | Tiles from Today's Rates: `1 kg ₹42`, `5 kg ₹210`, `Bag · 50 kg ₹2,000`. Selected tile has a green tint and a 1.5px green border. A rate the shop does not offer is not shown |
| Quantity | Stepper with a typed number. Decimal keypad for loose kg. Unit label next to it (bag, kg) |
| Sale price | 52px field with ₹ prefix, focused style. Helper: "Today's rate: ₹2,000. Change it only for this bill." |
| Item discount | An amount field plus a segmented control **Rupee | Percent** (neutral) |
| Summary card | `Rate` − `Discount` = `Line total`, tabular numerals |
| Actions | "Remove" (destructive tint with trash icon) and "Save item" (primary) |

**Rules**

- Changing the price here affects this bill only. Today's Rates are not changed.
- Discount in percent is rounded to the nearest rupee on the line total.
- Tax rows appear only if GST is turned on in UPI & GST settings. With GST off, there is no tax row.
- Remove asks for no confirmation, but shows an undo snackbar.

---

## 7. Review and Pay

A final step before the bill is saved. It keeps the main bill screen simple, and groups charges and payment together.

### Layout (top to bottom)

1. **Header:** "Review & pay", subtitle `Bill #240 · Customer name · date`, share button.
2. **Items summary:** one line, "2 items" with the first item names, the subtotal and an "Edit" link.
3. **Extra charges:** one collapsed row, "Extra charges · Shipping, discount" with "+ Add". When opened:
   - Shipping: ₹ field.
   - Discount: a ₹ | % switch and a field.
   - A breakdown card appears: Items, + Shipping, − Discount, **Bill amount**.
4. **Bill amount:** a card with the large total (26px bold).
5. **Payment:** segmented control **Unpaid | Cash | Online**, neutral selected state.
6. **Balance due:** card with "Balance due", a terracotta "Goes to udhari" pill, the amount (24px bold) and a credit guard line.
7. **Notes:** a dashed row, "Add notes or photos · private".
8. **Footer:** primary "Save & Share Bill · ₹amount".

### Payment cases

| Case | Behavior |
| --- | --- |
| **Cash, paid in full** | Received equals the bill amount. Balance due is ₹0. The balance card and credit guard are hidden. The Done step shows the paid state |
| **Cash, partial** | Received field with quick chips (`Full ₹2,320`, `Half ₹1,160`). The balance due is the difference and goes to udhari. Credit guard shows the customer's new udhari total |
| **Online** | Same as Cash. After saving, the shop's UPI QR is shown (assumption, see section 12) |
| **Unpaid** | The Received field is hidden. The whole bill amount goes to udhari. An optional due date is offered: In 7 days, In 15 days, Pick date |
| **Walk-in Cash customer** | Unpaid is hidden, because there is no customer to carry udhari. Received defaults to the full amount. No credit guard |

### Credit guard

- Shown on Review and Pay and on Screen 1 when the selected customer already has a balance or has a credit limit.
- Message patterns:
  - With overdue: "Yogesh Nagar has ₹3,078 overdue. New udhari total: ₹4,398."
  - With a limit: "Credit guard: new udhari total ₹5,578 of the ₹10,000 limit."
- Text is terracotta with a warning icon, never ruby.
- If the customer has Auto-block turned on and the new total would pass the limit: disable Save and show "This bill is over the ₹10,000 limit." with an option to ask for more payment now.
- If Auto-block is off, Save stays enabled and the message is a warning only.

---

## 8. Calculations

| Value | Formula |
| --- | --- |
| Line total | (Sale price × quantity) − item discount |
| Items subtotal | Sum of line totals |
| Bill amount | Items subtotal + shipping − bill discount (+ tax, only if GST is on) |
| Balance due | Bill amount − received (never below 0) |
| New udhari total | Customer's current balance + balance due |

- Received cannot be more than the bill amount. If more is typed, show a terracotta note: "More than the bill amount."
- All amounts use thousands separators and tabular numerals.
- Round to whole rupees unless the shop turns on paise (open question).

---

## 9. Component Usage

| Component | Where it is used in the bill flow |
| --- | --- |
| Primary button | Save & Share Bill, Done, Save item |
| Secondary button | Add items, Add (in the list) |
| Destructive tint button | Remove (line) |
| Segmented control | Walk-in Cash | Customer, Rupee | Percent, Unpaid | Cash | Online |
| Filter chips | Village chips, item category chips |
| Quick-fill chips | Full, Half, In 7 days, In 15 days |
| Status pills | Customer rows (Clear, Has Udhari, Overdue), Set price, Out of stock, Goes to udhari |
| Stepper | Bill lines, Add items rows, Edit item line |
| Inputs | Search, Paid, Received, Sale price, Discount, Shipping |
| Bottom sheet | Select customer, Add items, Edit item line |
| Undo snackbar | After removing a line, after saving |
| Switches | Not used in this flow |

Every status uses an icon and a label, not color alone. Terracotta is for pending money and warnings. Ruby is only for overdue amounts.

---

## 10. States and Edge Cases

| Situation | Handling |
| --- | --- |
| No items | Save disabled. Empty state in the items card |
| Customer type selected but no customer | Save disabled. A quiet hint under the segmented control: "Select a customer" |
| Item price ₹0 | "Set price" pill. Cannot be added until a price is entered |
| Item stock 0 | "Out of stock · 0" pill. Can be added after the line "Stock is 0. Sell anyway?" |
| Item stock lower than quantity | Terracotta note in the line: "Only 8 in stock" |
| Rate changed after the bill was started | Quiet note on the line: "Price changed since you added this" with an Update option |
| Double tap on Save | Button shows a spinner and ignores taps. A bill is saved once |
| Offline | The bill saves locally with "Offline · Saved locally". It syncs later. The Save button works as normal |
| Customer over limit with Auto-block | Save disabled with the message in section 7 |
| Back pressed with items in the bill | A confirmation sheet: "Discard this bill?" with Discard and Keep editing |
| Voice input unclear | Retry message in neutral text, not ruby |

---

## 11. Microcopy

| Place | Text |
| --- | --- |
| Screen title | New sale bill |
| Empty items | No items yet. Tap Add items or use voice. |
| Items hint | Tap unit to change |
| Customer search | Search name, father, village, phone… |
| Item search | Search item name… |
| Price missing | Set price |
| Stock zero | Out of stock · 0 |
| Price helper | Today's rate: ₹2,000. Change it only for this bill. |
| Extra charges | Extra charges · Shipping, discount |
| Balance pill | Goes to udhari |
| Notes row | Add notes or photos · private |
| Save button | Save & Share Bill · ₹2,320 |
| Snackbar | Bill #240 saved · Undo |

Keep wording short and in simple English with Hindi equivalents where the app already uses them (बोरी for bags, खुला for loose kg).

---

## 12. Assumptions and Open Questions

These were assumed in the mockups and need confirming.

1. **Online payment.** Assumed to mean UPI and to show the shop's QR code after saving. The QR screen is not designed yet.
2. **Walk-in Cash.** The rules in section 7 are specified, but the screen is not drawn.
3. **GST.** Tax rows appear only when GST is turned on. The layout for GST is not drawn.
4. **Stock at zero.** Assumed that selling is allowed after a confirmation. If negative stock should be blocked, the Add button becomes disabled.
5. **Credit limit and Auto-block.** The limit (₹10,000) and the Auto-block switch are taken from the Add customer screen.
6. **Paise.** Assumed whole rupees only.
7. **Recent customers first.** Not decided. The picker uses A to Z for now.
8. **Bill number.** Assumed to auto-increment and be editable.

---

## 13. What Was Borrowed and What Was Left Out

**Borrowed from the other app's flow**

- Bill number and date at the top, with edit.
- A full item list with price and stock, and an Add action.
- Selling unit per line (their BAG | KGS, here the Today's Rates tiles).
- Item discount in rupees or percent with a Rate − Discount = Total summary.
- Unpaid, Cash and Online payment choices, with Received and Balance Due.
- Optional due date for unpaid bills.
- Shipping and discount as extra charges.
- Private notes and photos.

**Kept from KhataWise**

- Walk-in Cash and Customer, voice input, credit guard, S/o father's name and village, the Total, Paid and Due footer, and Today's Rates as the source of prices.

**Left out**

- The blue header and stacked full-width form sections.
- Placeholder box images on items.
- The Services tab, since this is a grocery shop.
- All-caps buttons.
- Silent ₹0 items.

---

## 14. Accessibility and Hindi

- Minimum 44px tap targets for steppers, chips, buttons and close buttons.
- Text contrast of at least 4.5:1, using the verified ratios in the Color Palette Guidelines.
- Icon-only buttons (close, mic, share, steppers) have text labels for screen readers.
- Hindi labels use line-height 1.5 and about 1.05em size so matras are not clipped.
- Status is always shown with an icon and a label.
- Reduced motion: the mic pulse and sheet animations become static or instant.
- Numeric fields open the numeric keypad. Loose kg opens the decimal keypad.

---

## 15. Sample Data Used in the Mockups

All values are samples, except where noted.

- **Customers (from the Ledger screenshots):** Sumit Nagar (S/o Bipti Nagar, Aaghapur, ₹3,100), Yogesh Nagar (S/o Tikam Nagar, Gohra, ₹3,078, overdue 3 days), Rahul (S/o Ramesh, Gohra, ₹515), Ramu (S/o Kajal, Gohra, clear).
- **Items and rates (from Today's Rates screenshots):** Amul Dan Buffalo Special (50kg) ₹32 per kg, ₹160 per 5 kg, ₹1,550 per bag; Binola Khal / Cottonseed (50kg) ₹42, ₹210, ₹2,000.
- **Items from the other app's screenshots:** Rajhans Chana Churi (stock 8, price ₹0), RadhaGovind Khal (stock 16.43, price ₹0), MH Choker (stock 0, ₹870).
- **Invented for the mockups:** the bill lines (1 bag of Binola, 2 × 5 kg of Amul), totals (₹2,320), received ₹1,000, due ₹1,320, shipping ₹200, discount ₹20, bill amount ₹2,500, bill number #240 and date 29 Nov 2026 (taken from the other app's screens), and the ₹10,000 limit.

---

## 16. Related Documents

- KhataWise Color Palette Guidelines
- KhataWise Component Design Guidelines
- Design canvas: Ledger, Today's Rates, Edit rate, New sale bill, Add items, Edit item line, Select customer, Review & pay (Dark and Light)
