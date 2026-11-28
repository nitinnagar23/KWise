# KhataWise Color Palette Guidelines

Version 2 · Dark and Light themes · Contrast-verified

## 1. Principles

1. **One color, one meaning.** Green means action or good news. Terracotta means pending money. Ruby means overdue. Wheat gold means Today's Rates and brand accents. No color carries two meanings.
2. **Warm in both themes.** Dark mode uses an obsidian-pine base and light mode uses warm alabaster, so the two themes feel like one brand.
3. **Never rely on color alone.** Every status has an icon and a text label as well as a color.
4. **Readable in daylight.** Shopkeepers use the app in bright light, so text contrast beats subtle hierarchy.
5. **Depth from surfaces, not shadows.** Layers are separated by surface color and 1px borders.

## 2. Dark Theme: Obsidian Pine

| Token | Hex | Role |
| --- | --- | --- |
| Background | `#0C100E` | App canvas |
| Card | `#141A17` | Cards, list rows, panels |
| Raised | `#1C2420` | Inputs, segmented controls, steppers |
| Border | `#26312C` | 1px hairlines and card framing |
| Text | `#F4F1EA` | Headings, amounts, hero total |
| Secondary text | `#A7B2AC` | Village, father's name, subtitles |
| Muted text | `#7E8B84` | Hints, placeholders, metadata |
| Primary | `#24B486` | Solid buttons, active nav and tabs |
| On primary | `#04281D` | Text and icons on primary |
| Gold | `#D9B675` | Today's Rates, thin hairlines, avatar initials |
| Clear / Paid | `#52C99A` | Clear status and paid amounts |
| Udhari (pending) | `#E68A47` | Has Udhari status and pending amounts |
| Overdue | `#EC6478` | Overdue status and overdue amounts |

## 3. Light Theme: Warm Alabaster

| Token | Hex | Role |
| --- | --- | --- |
| Background | `#F7F4EE` | App canvas |
| Card | `#FFFFFF` | Cards, list rows, panels |
| Raised | `#F0EDE6` | Inputs, segmented controls, steppers |
| Border | `#E3DDD1` | 1px hairlines and card framing |
| Text | `#141F1A` | Headings, amounts, hero total |
| Secondary text | `#4D5B54` | Village, father's name, subtitles |
| Muted text | `#66716B` | Hints and placeholders (not on Raised) |
| Primary | `#0A5C44` | Solid buttons, active nav and tabs |
| On primary | `#FFFFFF` | Text and icons on primary |
| Gold (text) | `#8A5F10` | Today's Rates text |
| Gold (decoration) | `#9A6B16` | Hairlines and icons only |
| Clear / Paid | `#126F51` | Clear status and paid amounts |
| Udhari (pending) | `#B85014` | Has Udhari status and pending amounts |
| Overdue | `#B0163A` | Overdue status and overdue amounts |

## 4. Semantic Rules for Money States

| State | Color | Icon | Label |
| --- | --- | --- | --- |
| Clear / paid | Green (jade) | Check | Clear |
| Has udhari | Terracotta | Clock | Has Udhari |
| Overdue | Ruby | Warning triangle | Overdue 3 days |

- Color the amount on the right of a customer row with its status color, so a list scans by color and number.
- The total udhari on the hero card uses normal text color. It is a total, not a status.
- Terracotta and ruby are close in lightness, so the icon and the label are required, not optional.

## 5. Status Pill Recipe

- **Background:** the status color at 12% opacity in dark mode, 10% in light mode.
- **Border:** 1px, the status color at 25% opacity.
- **Text and icon:** the full status color.
- **Shape:** fully rounded, 12.5px semibold text, a 14px icon, 5px gap.
- **Light mode pill backgrounds** can also use flat tints: `#E8F5EF` for Clear, `#FDF2EA` for Udhari, `#FDF0F3` for Overdue.

## 6. Gold Discipline

Wheat gold is a rare accent for a grocery brand. Use it in three places only:

1. The Today's Rates button and item rate tags.
2. A thin 2px line at the top of the Total market udhari hero card, and avatar initials.
3. Premium or pro badges.

Never use gold for udhari balances, buttons, or large fills. In light mode, gold text must use `#8A5F10`. The lighter `#9A6B16` is for hairlines and icons only.

## 7. Contrast Reference

Targets: 4.5:1 for normal text, 3:1 for large text and UI graphics.

| Pair | Ratio |
| --- | --- |
| Dark: text on card | 15.7:1 |
| Dark: secondary on card | 8.1:1 |
| Dark: muted on card | 5.0:1 |
| Dark: gold on card | 9.2:1 |
| Dark: clear on card | 8.6:1 |
| Dark: udhari on card | 6.8:1 |
| Dark: overdue on card | 5.6:1 |
| Dark: on-primary on primary | 6.0:1 |
| Light: text on background | 15.4:1 |
| Light: secondary on background | 6.5:1 |
| Light: muted on background | 4.6:1 |
| Light: gold text on background | 5.1:1 |
| Light: clear on its pill | 5.5:1 |
| Light: udhari on its pill | 4.5:1 |
| Light: overdue on white | 7.0:1 |
| Light: white on primary | 8.0:1 |

Known limits:

- Dark muted text on the Raised surface is 4.5:1 at best (measured 4.47:1). Use secondary text there instead.
- Light muted text on the Raised surface is 4.3:1. Use secondary text there instead.

## 8. Typography

- **Latin and numbers:** Inter.
- **Hindi labels** (for example बोरी and खुला): Noto Sans Devanagari, so stroke weight and baseline match Inter.
- **Rupee amounts:** always `font-variant-numeric: tabular-nums` so digits align down a list.
- **Scale:** 28 (screen titles, bold), 17 (names and amounts, semibold), 14.5 (body, medium), 12.5 (captions and pills, semibold).
- **Hero total:** 30 to 32px bold with slight negative letter spacing.

## 9. Surfaces and Elevation

| Layer | Dark | Light |
| --- | --- | --- |
| Canvas | `#0C100E` | `#F7F4EE` |
| Card | `#141A17` | `#FFFFFF` |
| Raised control | `#1C2420` | `#F0EDE6` |
| Hairline | `#26312C` | `#E3DDD1` |

- Cards use a 1px border and no drop shadow.
- Bottom navigation uses the card surface with a 1px top border.
- The active nav item gets a pill in the primary color at 16% opacity with primary-colored text and icon.

## 10. Usage Rules

**Do**

- Use one solid primary button per screen, such as Make sale.
- Keep Share as an outline and other secondary actions on the Raised surface.
- Use neutral icon tiles in Settings, and keep color for badges such as 3 due and 2 new.
- Pair every status color with an icon and a label.

**Don't**

- Don't use green for decoration. It is reserved for actions and good states.
- Don't use pure white text or pure black backgrounds.
- Don't put gold on udhari balances.
- Don't use muted text on the Raised surface.
- Don't float buttons over list content. Place the Add Customer button in the layout above the nav bar.

## 11. Implementation Tokens

```css
:root {
  --bg: #F7F4EE;
  --card: #FFFFFF;
  --raised: #F0EDE6;
  --border: #E3DDD1;
  --text: #141F1A;
  --text-2: #4D5B54;
  --text-3: #66716B;
  --primary: #0A5C44;
  --on-primary: #FFFFFF;
  --gold: #8A5F10;
  --gold-line: #9A6B16;
  --clear: #126F51;
  --udhari: #B85014;
  --overdue: #B0163A;
}

:root[data-theme="dark"] {
  --bg: #0C100E;
  --card: #141A17;
  --raised: #1C2420;
  --border: #26312C;
  --text: #F4F1EA;
  --text-2: #A7B2AC;
  --text-3: #7E8B84;
  --primary: #24B486;
  --on-primary: #04281D;
  --gold: #D9B675;
  --gold-line: #D9B675;
  --clear: #52C99A;
  --udhari: #E68A47;
  --overdue: #EC6478;
}

/* Status pill: tint and border derive from the status color */
.pill { background: color-mix(in srgb, var(--status) 12%, transparent);
        border: 1px solid color-mix(in srgb, var(--status) 25%, transparent);
        color: var(--status); }
.amount { font-variant-numeric: tabular-nums; }
```
