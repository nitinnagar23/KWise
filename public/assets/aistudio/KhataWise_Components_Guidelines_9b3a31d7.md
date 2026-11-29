# KhataWise Component Design Guidelines

Version 2.1 · Dark and Light themes · Companion to the Color Palette Guidelines

---

## 1. Core Rules

1. **One solid green action per screen.** Only the main action (Make sale, + Customer, Save rate, Add rate) is solid green. Segmented controls, filters and secondary actions use neutral or tonal surfaces.
2. **Color is never the only signal.** Every status has an icon and a text label.
3. **Ruby means overdue money, nothing else.** Errors, retries and warnings use terracotta or neutral text, never ruby.
4. **Built for fast, one-handed billing.** Touch targets of 44px or more, big numbers, no confirmation popups for reversible actions.
5. **Hindi and English are equal.** Every label that can hold Hindi (बोरी, खुला, हिसाब) is sized and spaced for it.
6. **Depth comes from surface color and 1px borders.** No drop shadows.
7. **Quiet when healthy.** Show a tag or indicator only for exceptions (out of stock, pending sync, overdue), not for the normal state.

---

## 2. Foundations

| Property | Value |
| --- | --- |
| Spacing grid | 4pt: 4, 8, 12, 16, 20, 24 |
| Screen padding | 20px |
| Radius: controls and inputs | 14px |
| Radius: cards | 18px |
| Radius: bottom sheets | 24px top corners |
| Radius: pills and chips | fully rounded |
| Border | 1px, Border token |
| Button height | 48px |
| Input height | 52px |
| Filter chip height | 40px visual, 44px tap area |
| Stepper button | 44px |
| Switch | 52 × 30px track, 24px thumb |
| List row | 72px minimum |
| Minimum tap area | 44px |

### Surface steps

| Step | Dark | Light |
| --- | --- | --- |
| Canvas | `#0C100E` | `#F7F4EE` |
| Card | `#141A17` | `#FFFFFF` |
| Raised | `#1C2420` | `#F0EDE6` |
| Selected | `#28332E` | `#FFFFFF` |
| Border | `#26312C` | `#E3DDD1` |
| Border strong | `#33413A` | `#D6CFC1` |

---

## 3. Typography

| Use | Size | Weight |
| --- | --- | --- |
| Screen title | 28 (24 on sub-screens) | Bold |
| Hero total | 30 to 32 | Bold, slight negative tracking |
| Name and amount | 17 | Semibold |
| Body and input | 14.5 | Medium |
| Caption, pill, label | 12.5 | Semibold |

- **Fonts:** Inter for Latin and numbers, Noto Sans Devanagari for Hindi.
- **Numbers:** every rupee amount uses tabular numerals and thousands separators (₹1,550, not ₹1550), in lists and in inputs.
- **Devanagari:** increase Hindi text by about 1px (or 1.05em) when mixed with Latin, and set line-height to 1.5 on any button, pill, label or row that can contain Hindi. Tight line heights clip the matras (ि ी ु ू े).

---

## 4. Buttons

| Variant | Look | Used for |
| --- | --- | --- |
| Primary | Solid green, on-primary text | Make sale, + Customer, Save rate, Add rate |
| Secondary | Raised surface, 1px border, leading icon | Add item (with +) |
| Quiet | Neutral tonal fill, leading icon | Share (with share icon) |
| Destructive | Ruby tint with trash icon | Delete bill, in menus and sheets |
| Destructive confirm | Solid ruby | Only inside the delete confirmation sheet |

**States, defined for every button**

- **Pressed:** darken about 8% and scale to 0.98.
- **Disabled:** 40% opacity, no border glow, not tappable.
- **Loading:** spinner replaces the label and the button ignores taps. Make sale must never bill twice on a slow tap.

Keep destructive actions away from the primary action. Delete lives in an overflow menu (⋯) or on the bill screen, never as a text link under Save.

---

## 5. Status Pills

| State | Color | Icon | Label |
| --- | --- | --- | --- |
| Clear | Green | Check | Clear |
| Has Udhari | Terracotta | Clock | Has Udhari |
| Overdue | Ruby | Warning triangle | Overdue 3 days |

- Background is the status color at 12% (dark) or 10% (light), with a 1px border at 25%.
- Text and icon use the full status color. Icon is 14px, gap 5px.
- A pill never uses a color that does not match its state. On the hero card, "3 accounts due" is terracotta with the clock. Show a separate ruby pill, such as "1 overdue", only when something is overdue.

---

## 6. Amount Color Rule

| Customer state | Amount color |
| --- | --- |
| Clear (₹0) | Muted text |
| Has Udhari | Primary text |
| Overdue | Ruby (`#B0163A` light, `#EC6478` dark) |

Only overdue amounts are colored, so ruby stands out in a long list. The pill carries the state for the others. The hero total is primary text, because it is a total and not a status.

---

## 7. Inputs

- **Search field:** 52px, search icon, placeholder in the muted token.
- **Amount field:** a small label above (Amount), a ₹ prefix in secondary text, the value large and tabular.
- **Focus:** 1.5px green border plus a soft ring of 3px at 15% green. This must look different from an outlined button.
- **Error:** ruby is reserved, so use a terracotta border and 12px helper text below, with a warning icon.
- **Partial repayment:** under the amount field show a live helper line (Remaining balance: ₹2,078) and quick-fill chips (Full ₹3,078, +₹500, +₹1,000). If the amount is more than the balance, show a terracotta note before saving.

---

## 8. Segmented Control and Filter Chips

| Element | Dark | Light |
| --- | --- | --- |
| Track | Raised `#1C2420` | Raised `#F0EDE6` |
| Active segment | Selected `#28332E`, 1px Border strong | Selected `#FFFFFF`, 1px Border strong |
| Active text | Text token, semibold | Text token, semibold |

- Never use solid green for the active segment.
- Filter chips: inactive is Raised with a border and secondary text. Active is a green tint (16%) with green text and a 1px green border at 30%.
- Chips are 40px tall with a 44px tap area and 8px between them. A row of chips may scroll sideways.
- Use chips for exceptions, for example "Out of stock", rather than a chip for the normal state.

---

## 9. Switches

- 52 × 30px track, 24px thumb, 1px border.
- **On:** primary track, on-primary thumb.
- **Off:** Raised track with a Border strong outline, muted thumb.
- **Disabled:** 45% opacity. Use this for a switch that cannot be turned off, such as the last active rate, instead of showing an error after the tap.
- The whole row is the tap target, not only the switch.

---

## 10. Cards and List Rows

**Hero total card**

- Card surface, 18px radius, 1px border, content clipped inside the card.
- A 2px wheat-gold line along the top, fading at both ends.
- Total in primary text at 30 to 32px, with a terracotta pill ("3 accounts due").

**Customer row**

- Avatar 44px with initials in wheat gold on Raised.
- Line 1: name. Right column: amount and status pill, fixed width.
- Line 2: put "S/o" father's name first, then the village, for example `S/o Tikam Nagar · Gohra`. The village truncates if needed, the father's name does not. Allow two lines rather than cutting the father's name, because customers often share a first name.

---

## 11. Stepper

The stepper uses the same container in two modes.

| Mode | Used for | Behavior |
| --- | --- | --- |
| Integer | Bags (बोरी), pieces | Minus, tappable number, plus. Steps by 1. |
| Decimal | Loose kg (खुला), litres | Tappable number opens a decimal keypad. Keep the quick chips (½, 1, 2, 5). |

- Tapping the number lets the user type it, so 25 bags is one entry instead of 25 taps.
- Minus is dimmed and disabled at the minimum.
- Buttons are 44px. In light mode the minus button has a 1px Border strong outline so its edge is clear in daylight.

---

## 12. Today's Rates

Today's Rates is the shop's own selling price list for its items, for example Binola Khal at ₹2,000 for a 50 kg bag. It is not a market rate. Avoid the words "live" and "commodity" in this screen.

### Rates list

- **Header:** back button, title "Today's rates", subtitle `10 items · Tap a price to edit`, and a share button.
- **Search:** "Search item name…" at 52px.
- **Filters:** All, Loose grain, Bagged, Out of stock.
- **Item card:** name on top, wrapping to two lines (never truncated), then a row of price tiles.
- **Price tiles:** three equal columns: 1 kg, 5 kg, Bag (with the bag size, for example `Bag · 50 kg`). The columns line up on every card so prices can be compared down the list. A rate that is not offered shows a dashed tile with "—" and does not resize the others.
- **Editing:** tapping a price tile edits it with a numeric keypad. There is no separate pencil button.
- **Tags:** show "Updated today" (wheat gold) only on items changed today. Show "Out of stock" only when an item is out of stock. Do not tag items that are in stock.
- **Add rate:** a full-width primary button in a bottom bar, not a floating button over the cards.
- **Price changes:** show the old price in muted text with a small neutral arrow. Do not use green or red, because those colors already mean paid and overdue.
- **Billing link:** if a price changed after a bill was started, show a quiet note in the Calculator so old prices are not used by mistake.

### Edit rate screen

- **Header:** back button, title "Edit rate", the item name as subtitle, and a ⋯ button. Delete item lives in the ⋯ menu and opens the delete confirmation sheet.
- **Item name:** labeled field.
- **Rates shown to customers:** one card with three rows (1 kg, 5 kg, Bag). Each row has a label, the ₹ price field and a switch. The Bag row has a kg field and a ₹ price field.
- **Last active rate:** its switch is disabled, and a quiet line under the card says "At least one rate must stay on."
- **In stock:** one switch row. Helper text: "Customers see an Out of stock tag when off."
- **Save rate:** primary button in a bottom bar. Show an undo snackbar after saving.

---

## 13. Bottom Sheets

- 24px top radius, a drag handle, Card surface with a Border strong top line.
- **Delete confirmation:** show the customer name (or item name), the amount and the date. Actions are a solid ruby Delete button and a neutral Cancel.
- **Repayment sheet:** the amount field with remaining balance and quick-fill chips.

---

## 14. Feedback and System Components

| Component | Rule |
| --- | --- |
| Undo snackbar | For reversible actions (sale saved, repayment recorded, rate saved, archive). Shows `Sale of ₹500 saved · Undo` for 5 seconds, above the bottom bar. |
| Delete confirmation | Only for high-stakes actions such as deleting a bill or an item. Never combine it with an undo snackbar on the same action. |
| Empty state | Icon, one line of what will appear here, one primary action. Used for no bills today and for no search matches. |
| Loading skeleton | Pulsing blocks in Raised (`#1C2420` dark, `#F0EDE6` light). |

**Sync indicator** is quiet when healthy.

| State | Display |
| --- | --- |
| Synced | A small muted check with "Saved 6:31 PM". No green pill. |
| Pending | An 8px terracotta dot with "Syncing 2…" |
| Offline | A muted cloud-off icon with "Offline · Saved locally" |

If offline lasts a long time, raise it to a visible banner.

---

## 15. Calculator Mic Button

| State | Look |
| --- | --- |
| Idle | Raised surface, mic icon, 48px |
| Listening | A soft pulsing green ring and a live transcript strip above the keypad, so numbers can be checked as they are spoken |
| Processing | A small spinner inside the button |
| Retry | Neutral text with an icon: "Couldn't hear. Tap to retry." |

The pulse is replaced by a static ring when the device has reduced motion turned on.

---

## 16. Motion and Feedback

- Short transitions of 120 to 180ms. Press scale 0.98.
- A light haptic on stepper taps, a stronger one when a sale is saved.
- Respect the reduced-motion setting everywhere.

---

## 17. Accessibility

- 44px minimum tap areas, 4.5:1 text contrast (see the Color Palette Guidelines for verified ratios).
- Every status has an icon and a label.
- Icon-only buttons have text labels for screen readers.
- Hindi text uses the line height and size rules in section 3.

---

## 18. Do and Don't

**Do**

- Keep one solid green button per screen.
- Use tabular numerals and thousands separators for every amount.
- Show the father's name on customer rows.
- Let item names wrap instead of truncating.
- Use undo for reversible actions and a confirmation sheet only for deletes.
- Tag exceptions only (out of stock, updated today, overdue).

**Don't**

- Don't use green for the segmented control or for decoration.
- Don't use ruby for anything except overdue money.
- Don't color Today's Rates prices green or red.
- Don't tag every row "In stock".
- Don't truncate the S/o line first.
- Don't float a button over list content. Use a bottom bar or place it in the layout.
- Don't put Delete directly under Save.

---

## 19. Implementation Tokens

```css
:root {
  --selected: #FFFFFF;
  --border-strong: #D6CFC1;
  --radius-control: 14px;
  --radius-card: 18px;
  --radius-sheet: 24px;
  --btn-h: 48px;
  --input-h: 52px;
  --focus-ring: 0 0 0 3px rgba(10, 92, 68, 0.14);
}

:root[data-theme="dark"] {
  --selected: #28332E;
  --border-strong: #33413A;
  --focus-ring: 0 0 0 3px rgba(36, 180, 134, 0.16);
}

.btn:active { transform: scale(0.98); filter: brightness(0.92); }
.btn:disabled { opacity: 0.4; pointer-events: none; }
.switch { width: 52px; height: 30px; border-radius: 15px; }
.switch[aria-disabled="true"] { opacity: 0.45; }
.amount { font-variant-numeric: tabular-nums; }
.hi { line-height: 1.5; font-size: 1.05em; }
```
