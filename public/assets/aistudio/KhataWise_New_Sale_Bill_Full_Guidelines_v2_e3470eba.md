# KhataWise New Sale Bill: Full Guidelines

Version 2.0 · Dark and Light themes · Replaces v1.0 · Uses the Color Palette Guidelines and Component Design Guidelines (v2.1)

---

## 0. What Changed from v1

**Flow**

- The bill is now made on **one screen**. The old "New sale bill" and "Review & pay" screens are merged.
- The "Bill saved" screen and the "Bill detail" screen are merged into **one finished bill preview**.
- The customer picker, the Add items sheet and the Edit item line sheet are unchanged. They stay as bottom sheets.

**Content**

- Extra charges (shipping) and discounts are always shown in the bill, in the preview and in anything shared.
- The footer shows Bill amount and Udhari due, so the money is visible while scrolling.
- The credit guard is quiet by default and becomes a warning only when needed.
- Delete and Return move into a ⋯ menu.

**Problems found in the current build, now covered by rules in this document**

| # | Problem | Rule that fixes it |
| --- | --- | --- |
| 1 | Bill detail does not show extra charges or discount | Section 6: the breakdown is always shown |
| 2 | A line total does not match its price (Chana Chilka: 1 bag × ₹1,390 shows ₹1,450) | Section 8: data consistency |
| 3 | Item name repeated: "Binola Khal / Cottonseed (50kg) (50 kg)" | Section 8: names |
| 4 | Mixed price formats (₹30.00/kg and ₹1,390) | Section 8: formats |
| 5 | "Part udhari" and "Udhari due" shown in ruby | Section 9: ruby is for overdue money only |
| 6 | Delete button in the header beside All Bills | Section 6: ⋯ menu |
| 7 | "1 items" | Section 8: plurals |
| 8 | Credit guard shown for a clear customer | Section 3: credit guard rule |

---

## 1. Purpose and Principles

The New Sale Bill is the most used flow in the app. A shopkeeper makes dozens of bills a day, often one-handed, in bright light, with a customer waiting.

1. **Speed first.** Common sales take few taps: pick customer, tap items, save. Everything optional is collapsed or inline.
2. **One screen to make the bill, one screen to see it.** No extra review step.
3. **Money is always visible.** Bill amount and udhari due stay on screen while the shopkeeper scrolls.
4. **Show everything that was charged.** Shipping, discount, received amount and udhari are never hidden after saving.
5. **Protect against mistakes.** Zero prices, zero stock, a second tap on Save, and an over-limit customer are caught before the bill is saved.
6. **Identify customers by father's name and village.**
7. **Use the shop's own rates.** Units and prices come from Today's Rates. They can be overridden for one bill only.
8. **One solid green action per screen.**

---

## 2. Flow Overview

| Step | Screen | Purpose |
| --- | --- | --- |
| 1 | **New sale bill** (one screen) | Customer, items, extra charges, payment and save |
| 1a | Select customer (sheet) | Find a customer by name, father's name, village or phone |
| 1b | Add items (sheet) | Find items and add them with price and stock visible |
| 1c | Edit item line (sheet) | Change unit, quantity, price or discount for one line |
| 2 | **Bill preview** (one screen) | The finished bill. Shown after saving and when opening a bill from All Bills |

Add customer (name, father's name, mobile, village, credit limit) is an existing screen and is unchanged.

---

## 3. Screen 1: New Sale Bill (One Screen)

The screen scrolls. The header stays at the top and the footer stays at the bottom.

### Scroll order

1. Customer card
2. Bill items card
3. Extra charges card
4. Payment card
5. Private notes row

### Header

- Back button, title "New sale bill", subtitle `Bill #1005 · 29 Nov 2026`, and a mic button.
- Bill number and date are tappable to edit.
- Back with items in the bill asks "Discard this bill?" with Discard and Keep editing.

### Customer card

- Label "CUSTOMER" with "+ New customer".
- Segmented control **Walk-in Cash | Customer**. The selected segment is neutral (Selected surface, strong border), never solid green.
- Selected customer row: avatar initials in wheat gold, name, `S/o father · Village`, the amount owed and a status pill, and a **Change** link.
- Tapping Change or the row opens the Select customer sheet.
- The amount is ruby only when overdue. Has Udhari uses normal text. Clear is muted.

### Bill items card

- Header "BILL ITEMS · 1" with the hint "Tap unit to change".
- Each line: item name (wraps, never truncated), price per unit in secondary text, the line total on the right, a unit chip (`1 kg ▾`) and a stepper with a typed number. Buttons are 44px.
- Tapping the line opens the Edit item line sheet.
- A full-width secondary button "Add items" with a + icon sits at the bottom of the card.
- Empty state: "No items yet. Tap Add items or use voice."

### Extra charges card

Inline on the same screen. It can be collapsed to one row and opened in place.

- **Collapsed:** "Extra charges · Shipping, discount" with "+ Add".
- **Open:** header "Extra charges" with "Shipping, bill discount" below and a **Hide** link.
  - **Shipping / delivery:** ₹ field.
  - **Bill discount:** a **₹ | %** switch (neutral) and a field. The field uses the focused style while it is being edited.
  - **Breakdown card** (Raised surface): Items, + Shipping, − Discount (with the percent shown, for example `− Discount (6%)`), a divider, and **Bill amount**.
- Once any value is entered, the card stays open when the screen is reopened for edit.

### Payment card

- Label "PAYMENT" and a neutral segmented control **Unpaid | Cash | Online**.
- Content depends on the choice:

| Choice | What shows |
| --- | --- |
| **Unpaid** | "Due date · optional" with chips: In 7 days, In 15 days, and a chosen date chip (for example `Due 6 Dec`, green tint when selected). The whole bill amount goes to udhari |
| **Cash** | A **Received** field (focused style) with quick chips: `Full ₹150`, `Half ₹75`. Anything not received goes to udhari |
| **Online** | Same as Cash. After saving, the shop's UPI QR is offered (assumption, see section 12) |
| **Walk-in Cash customer** | Unpaid is hidden. Received defaults to the full amount. No udhari lines |

- Below a divider: **Balance due** with a terracotta "Goes to udhari" pill and the amount (24px bold). Hidden when the balance is ₹0.
- Under it, one credit guard line (see below).

### Credit guard rule

| Situation | Display |
| --- | --- |
| Customer has no overdue amount and the new udhari total is under half of the limit | Quiet note in secondary text with an info icon: "New udhari total ₹150 of the ₹10,000 limit." |
| Customer has an overdue amount, or the new total is half of the limit or more | Terracotta warning with a warning icon: "Yogesh Nagar has ₹3,078 overdue. New udhari total: ₹4,398." |
| New total passes the limit and Auto-block is on | Save is disabled. Message: "This bill is over the ₹10,000 limit." with an option to take more payment now |
| New total passes the limit and Auto-block is off | Terracotta warning, Save stays enabled |
| Balance due is ₹0 | No credit guard line |

The credit guard is never ruby.

### Private notes row

Dashed row, "Add notes or photos · private". Not printed or shared.

### Fixed footer

- Left: **BILL AMOUNT** and the amount (24px bold). Right: **UDHARI DUE** and the amount.
- Both amounts use normal text color. Udhari due is not ruby.
- Primary button **Save & Share Bill**. Disabled until there is at least one item and, for a customer bill, a customer.
- The button shows a spinner and ignores taps while saving, so a bill cannot be saved twice.

---

## 4. Sheets (Unchanged from v1)

### 4a. Select customer

| Element | Rule |
| --- | --- |
| Sheet | 24px top radius, drag handle, dimmed screen behind |
| Title | "Select customer" and a 44px close button |
| Search | 52px, focused on open. Placeholder: "Search name, father, village, phone…". Searches all four fields |
| Village chips | `All · 4`, then one chip per village with its count (`Gohra · 3`, `Aaghapur · 1`). The row scrolls sideways |
| Count line | "4 customers · A–Z" |
| New customer row | First row, dashed outline, plus icon, opens Add customer |
| Customer rows | Same as the Ledger: avatar, name, `S/o father · Village`, amount and status pill |

Tapping a village chip filters at once. Search filters within the selected chip. Tapping a row selects the customer and returns to the bill.

### 4b. Add items

| Element | Rule |
| --- | --- |
| Search and chips | "Search item name…", chips All, Loose grain, Bagged, Out of stock |
| Item row | Name (wraps), sub line with price and stock, action on the right |
| Not in bill | Secondary "Add" button with a + icon (44px) |
| In bill | Stepper |
| Bottom bar | Item count and running total, and a primary "Done" |

- **Price is ₹0 or missing:** terracotta "Set price" pill. Tapping Add opens Edit item line with the price field focused. An item with no price is never added silently.
- **Stock is 0:** terracotta "Out of stock · 0" pill. The item can still be added after the line "Stock is 0. Sell anyway?"
- In-stock items show no tag. Tags are for exceptions only.

### 4c. Edit item line

| Section | Content |
| --- | --- |
| Unit | Tiles from Today's Rates (`1 kg ₹42`, `5 kg ₹210`, `Bag · 50 kg ₹2,000`). Selected tile has a green tint and border |
| Quantity | Stepper with a typed number. Decimal keypad for loose kg |
| Sale price | ₹ field. Helper: "Today's rate: ₹2,000. Change it only for this bill." |
| Item discount | Field plus **Rupee | Percent** switch |
| Summary | `Rate` − `Discount` = `Line total` |
| Actions | "Remove" (destructive tint) and "Save item" (primary) |

Changing the price here affects this bill only. Tax rows appear only if GST is on. Remove shows an undo snackbar.

---

## 5. Calculations

| Value | Formula |
| --- | --- |
| Line total | (Sale price × quantity) − item discount |
| Items | Sum of line totals |
| Bill discount | Entered amount, or the percent of (Items + Shipping), rounded to the nearest rupee |
| Bill amount | Items + Shipping − Bill discount (+ tax, only if GST is on) |
| Received | Entered amount, or the full amount for Walk-in Cash |
| Balance due | Bill amount − Received (never below 0) |
| New udhari total | Customer's current balance + Balance due |

Example from the current build: Items ₹140, Shipping ₹20, Discount 6% of ₹160 = ₹9.60, shown as ₹10, Bill amount ₹150.

- Received cannot be more than the bill amount. If more is typed, show a terracotta note: "More than the bill amount."
- Whole rupees only unless the shop turns on paise.
- **Confirm:** the percent discount is taken on Items + Shipping, as the current build does. If it should be on Items only, the example becomes ₹8 and a bill amount of ₹152.

---

## 6. Screen 2: Bill Preview (Finished Bill)

One screen for the bill just saved and for any bill opened from All Bills.

### Two entry states

| Entry | Difference |
| --- | --- |
| Right after saving | A green-tint banner at the top: "Bill saved · ₹150 added to Ramu's udhari". Share on WhatsApp is the primary button |
| From All Bills | No banner. Same content and buttons |

### Layout

1. **Header:** back button, title "Bill #1005", subtitle `29 Nov 2026 · 2:27 PM`, ⋯ menu.
2. **Customer card:** avatar, name, `S/o father · Village`, and a status pill (Clear, Has Udhari or Overdue). For a Walk-in Cash bill, show "Walk-in Cash".
3. **Bill card:**
   - "ITEMS" label.
   - Each line: name (wraps), `5 kg × ₹28 per kg` in secondary text, and the line total on the right.
   - Breakdown: Items, + Shipping, − Discount (with percent if used). Rows with ₹0 are hidden, so a bill with no charges shows only Items.
   - Divider, then **Bill amount** (22px bold).
   - **Received · Cash / Online / Unpaid** and the amount. The method is named.
   - **Udhari due** with the amount, and a pill with the due date if one was set (`Due 6 Dec`). Hidden when ₹0.
   - Divider, then **New udhari total** for the customer.
   - Private notes are shown to the shopkeeper only, never in shared content.
4. **Fixed footer actions:**
   - Primary **Share on WhatsApp**.
   - Row of three secondary buttons: **Picture** (share picture receipt), **Edit**, **New bill**.

### ⋯ menu

- **Return items:** opens the return flow (not designed in this document).
- **Delete bill:** destructive, opens a confirmation sheet showing customer, amount and date, with a solid ruby Delete and a neutral Cancel.
- Delete and Return are never shown as buttons next to Share or in the header.

### Shared content

The WhatsApp message and the picture receipt include the same information as the preview: shop name, bill number, date, customer, items with quantity and price, shipping, discount, bill amount, received with method, udhari due and due date. Private notes are excluded.

---

## 7. Component Usage

| Component | Where it is used |
| --- | --- |
| Primary button | Save & Share Bill, Share on WhatsApp, Done, Save item |
| Secondary button | Add items, Add, Picture, Edit, New bill |
| Destructive tint button | Remove (line) |
| Segmented control | Walk-in Cash \| Customer, ₹ \| %, Rupee \| Percent, Unpaid \| Cash \| Online |
| Filter chips | Village chips, item category chips |
| Quick-fill chips | Full, Half, In 7 days, In 15 days, chosen due date |
| Status pills | Customer status, Set price, Out of stock, Goes to udhari, Due date |
| Stepper | Bill lines, Add items rows, Edit item line |
| Inputs | Search, Shipping, Discount, Received, Sale price |
| Bottom sheet | Select customer, Add items, Edit item line, Delete confirmation |
| Banner | "Bill saved" on the preview |
| Undo snackbar | After removing a line |

---

## 8. Data Consistency and Formatting

These rules prevent the mismatches found in the current build.

1. **Line totals must be exact.** Line total = price × quantity − item discount. If the total differs from price × quantity for any reason, show the difference as its own visible line (for example "Discount" or "Adjustment"). A line must never show "1 bag × ₹1,390" with a total of ₹1,450.
2. **Item names are shown once.** Do not append the unit or pack size to a name that already contains it. "Binola Khal / Cottonseed (50kg)" is shown as is, with the unit on the quantity line.
3. **One price format.** ₹ with thousands separators and no decimals (₹1,390, ₹30). Show paise only if the shop turns on paise, and then show them on every price.
4. **Per-unit prices read the same way everywhere.** `5 kg × ₹28 per kg`, `1 bag × ₹1,390`.
5. **Correct plurals.** "1 item", "2 items".
6. **Tabular numerals** for every amount.
7. **The preview totals must add up** on screen: Items + Shipping − Discount = Bill amount; Bill amount − Received = Udhari due.

---

## 9. Color Rules in This Flow

| Element | Color |
| --- | --- |
| Primary action (Save & Share Bill, Share on WhatsApp) | Solid green |
| Selected segments and switches | Neutral Selected surface |
| Selected chips (due date, village) | Green tint |
| Clear status | Green |
| Has Udhari, Part udhari, Udhari due, Goes to udhari, Due date, credit guard warnings, Set price, Out of stock | Terracotta |
| Overdue amount and Overdue pill | Ruby (the only ruby in this flow) |
| Bill amount, Udhari due and balance amounts | Normal text color |
| Wheat gold | Customer avatar initials only |

"Part udhari" and "Udhari due" are not overdue, so they are terracotta or normal text, never ruby.

---

## 10. States and Edge Cases

| Situation | Handling |
| --- | --- |
| No items | Save disabled. Empty state in the items card |
| Customer selected but not chosen | Save disabled. Hint "Select a customer" under the segmented control |
| Item price ₹0 | "Set price" pill. Cannot be added until a price is entered |
| Item stock 0 | "Out of stock · 0" pill. Can be added after "Stock is 0. Sell anyway?" |
| Quantity higher than stock | Terracotta note in the line: "Only 8 in stock" |
| Rate changed after the line was added | Quiet note: "Price changed since you added this" with Update |
| Double tap on Save | Spinner, taps ignored, one bill saved |
| Offline | Bill saves locally. Preview shows "Offline · Saved locally" in muted text |
| Customer over limit with Auto-block | Save disabled with the over-limit message |
| Back with items in the bill | "Discard this bill?" sheet |
| Voice not understood | Neutral retry message, never ruby |
| Received typed above the bill amount | Terracotta note, Save stays enabled until corrected |
| Bill has no shipping or discount | Preview shows only Items, no empty rows |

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
| Save button | Save & Share Bill |
| Preview banner | Bill saved · ₹150 added to Ramu's udhari |
| Preview buttons | Share on WhatsApp, Picture, Edit, New bill |

---

## 12. Assumptions and Open Questions

1. **Percent discount base.** Assumed to be Items + Shipping, as in the current build. Confirm (section 5).
2. **Online payment.** Assumed to mean UPI with a QR code offered after saving. The QR screen is not designed.
3. **Walk-in Cash.** Rules are specified, but the screen is not drawn.
4. **Cash and Online versions** of the payment card are specified, but only the Unpaid version is drawn.
5. **GST.** Tax rows appear only when GST is on. The layout is not drawn.
6. **Stock at zero.** Selling is allowed after a confirmation.
7. **Credit limit and Auto-block** come from the Add customer screen. The ₹10,000 limit is sample data.
8. **Return flow** is not designed.
9. **Paise.** Whole rupees only.
10. **Bill number** auto-increments and can be edited.
11. **The Chana Chilka mismatch** (₹1,390 shown, ₹1,450 total) needs to be checked in the app to learn whether it is a bug or a hidden charge.

---

## 13. Accessibility and Hindi

- 44px minimum tap targets for steppers, chips, buttons, close buttons and the ⋯ menu.
- Text contrast of at least 4.5:1, using the verified ratios in the Color Palette Guidelines.
- Icon-only buttons (close, mic, share, ⋯, steppers) have text labels for screen readers.
- Hindi labels use line-height 1.5 and about 1.05em size so matras are not clipped.
- Every status has an icon and a label.
- Reduced motion: the mic pulse and sheet animations become static or instant.
- Numeric fields open the numeric keypad. Loose kg opens the decimal keypad.

---

## 14. Sample Data Used in the Mockups

- **Taken from the user's screenshots of the current build:** customer Ramu (S/o Kajal, Gohra), Bill #1005, date 29 Nov 2026, item Makka (मक्का / Yellow Maize Grain) at ₹28 per kg, 5 kg, shipping ₹20, a 6% discount (₹10), bill amount ₹150, due date 6 Dec, the ₹10,000 limit.
- **From the Ledger and Today's Rates screenshots:** the four customers (Sumit Nagar, Yogesh Nagar, Rahul, Ramu) and the item rates.
- **Invented for the mockups:** the saved time 2:27 PM.

---

## 15. Related Documents

- KhataWise Color Palette Guidelines
- KhataWise Component Design Guidelines
- Design canvas: New sale bill (one screen) and Finished bill preview, in Dark and Light, plus the earlier customer picker, Add items and Edit item line sheets
