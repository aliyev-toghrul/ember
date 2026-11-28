# Ember V1.1 — UI Design References & Anti-Slop Pattern Guide

> Curated from user-provided X references, uploaded screenshots, and verified productivity-UI design patterns.  
> For integration into `PROJECT.md` and `docs/UI_DESIGN_REFERENCES.md` inside the isolated Ember V1.1 Teamwork workspace.

---

## 1. User-Provided Sources

### A. X Post Reference
- **URL:** `https://x.com/seanaiux/status/2122778549937422352`
- **Author & Topic:** Sean Galt (`@seanaiux`) — *"Minimalistic Productivity UI"*
- **Note:** The exact status ID is not publicly indexed in search; the visual design is captured directly in `uploaded_media_0_1795847895799.png`.

### B. Uploaded Reference Screenshots
All 6 source images reside at `/home/jowker/.gemini/antigravity-cli/brain/59af694a-23e0-41ce-bf2d-5fc4715d8d18/.user_uploaded/`:

1. **`uploaded_media_0_1795847895799.png` — Sean Galt (`@seanaiux`, Minimalistic Productivity UI)**
   - **Visual pattern:** Dark obsidian bento-grid dashboard inside a calm rounded frame.
   - **Top bar:** Compact greeting/context on the left + `Today | Week | Month` segmented pill switcher + compact notification/status icon on the right.
   - **4-Card Bento Grid:**
     - **Energy card:** Prominent tabular headline figure (`78%` in demo — *see §3 scientific guardrail: never invent synthetic scores in Ember*) paired with a warm ember-orange 7-bar peak column chart.
     - **Sleep / Consistency card:** Primary duration readout (`7h 42m` in demo) over an indigo dot-matrix activity/consistency grid.
     - **Focus card:** Minimalist circular progress ring + large tabular countdown/elapsed display (`25:00`) + single clean pill action button.
     - **Ambient / Sound card:** Subtle purple/indigo vertical-bar audio waveform strip with compact media control (optional / secondary if audio exists in baseline).

2. **`uploaded_media_1_1795847895799.png` — Noah (`@noahelhadedy`, "Websites for Design Engineers")**
   - **`interfacecraft.dev`** — Toolkit and AI-agent workflow focused on high-fidelity React interface animations.
   - **`motion-primitives.com`** — React + Tailwind CSS + Motion/Framer Motion UI primitives (text effects, interactive containers, smooth transitions).
   - **`reactbits.dev`** — Open-source library of copy-paste animated React components, backgrounds, text effects, and micro-interactions.
   - **`motion.dev`** — Production animation engine (`motion/react`) for layout transitions, springs, gestures, and shared-element motion.
   - **`devouringdetails.com`** — Interactive interaction-design reference manual by Rauno Freiberg dissecting subtle craft details and React mechanics.
   - **`designbookmark.com`** — Organized directory of UI resources, icon packs, and inspiration references.
   - **`neaticons.com`** — Multi-style icon set (rounded/sharp, line/solid) with React component support and subtle hover micro-animations.
   - **`shotreel.app`** — Browser editor that turns static screenshots/clips into looping showcase videos (**use for release demos/presentations only, not app runtime**).

3. **`uploaded_media_2_1795847895799.png` — fil (`@fildotai`, `felipebasurto/unslop-ui`)**
   - **Resource:** `felipebasurto/unslop-ui` — Anti-AI-slop UI review checklist/skill (`npx skills add felipebasurto/unslop-ui -g` shown in tweet).
   - **Core rules demonstrated in screenshot & docs:**
     - Cut the *"subtitle reflex"* (don't put a redundant explanatory subtitle under every section heading).
     - Remove decorative uppercase `"eyebrow"` labels and fake `01 //`, `02 //` numbering.
     - Remove *"botsplaining"* copy (e.g., `"The buttons already show what it says"` / `"Click the button above to get started"`).
     - Remove redundant decorative icons when the button/control label already states the action clearly.
     - Remove fake status badges and visual clutter.
   - **Policy note:** **Do NOT execute `npx skills add felipebasurto/unslop-ui -g`** without explicit install consent and external-skill security audit. Apply `unslop-ui`'s design principles directly in Ember's UI implementation and reviewer gates alongside existing local `ui-ux-pro-max` / `frontend-design` skills.

4. **`uploaded_media_3_1795847895799.png` — wluha (`@cryptowluha`)**
   - **`Motion Canvas` (`github.com/motion-canvas`)** — TypeScript code-driven vector animation engine for technical explainers/videos (**for demo/documentation videos only, not Ember runtime UI**).
   - **`Lottie`** — Lightweight JSON vector animations; optional for small onboarding/empty-state accents and **strictly gated by `prefers-reduced-motion`**.

5. **`uploaded_media_4_1795847895799.png` & `uploaded_media_5_1795847895799.png` *(duplicate of image 4)* — Nero (`@neropursue`, UI Component & Motion Libraries)**
   - **`horizonx.so`** — React, TypeScript, Tailwind CSS, Base UI, and Motion UI kits + Figma design tokens.
   - **`bencho.dev`** — 180+ tactile React micro-interactions (dials, steppers, sliders, toggles, card swaps) and subtle optional UI sound cues.
   - **`transitions.dev`** — Focused self-contained CSS custom properties and React layout transitions: smooth card resizes, numeric digit flips, origin-aware dropdowns, modal scaling, and panel reveals.
   - **`boardui.com`** — Data-dense React + Tailwind CSS v4 + React Aria dashboard system (data tables, grids, date pickers, heatmaps, stacked charts).
   - **Visual patterns in the crisp light-mode preview (`uploaded_media_4`):**
     - Stacked vertical mini-bar distribution cards with compact `Day | Week` pill toggle and prominent `tabular-nums` metric headline.
     - Tactile tick-ruler numeric stepper (`-  95  +` over a fine vertical tick scale) for fast, high-craft quantitative input.
     - Horizontal segmented allocation bars paired with compact color-dot category legend pills (`Chat`, `Files`, `Tools`, etc. style).

---

## 2. Additional Curated Productivity & Analytics Patterns (Linear / Raycast / Oura-Inspired)

- **Layered Dark & Light Surface System (Parity Required):**
  - **Dark Mode (Ember primary nocturnal aesthetic, inspired by `uploaded_media_0`):**
    - Base canvas: `#09090B` (deep obsidian charcoal, avoiding stark `#000000`)
    - Elevated cards: `#121216` / `#141417`
    - Interactive/floating controls: `#1E1E24`
    - Hairline borders: `1px solid rgba(255, 255, 255, 0.08)` (hover illumination to ~`0.16–0.20`)
    - Primary warm Ember accent: `#F97316` / `#EA580C` (energy/peak bars, primary action ring)
    - Semantic secondary accents: muted teal/emerald (active focus/session ring), cool indigo/violet (consistency/calendar dot-matrix)
  - **Light Mode (High-craft daylight counterpart, inspired by `uploaded_media_4`):**
    - Soft warm off-white canvas (`#F7F7F8`) with crisp white cards (`#FFFFFF`), `1px` cool hairline borders (`rgba(15, 23, 42, 0.08)`), muted slate labels (`#64748B`), and high-contrast ink figures (`#09090B`).
- **Typography & Numeric Discipline:**
  - Clean technical sans-serif (`Inter`, `Geist`, or system geometric sans).
  - **Mandatory `font-variant-numeric: tabular-nums`** on all timers, durations, percentages, sample sizes (`n = ...`), and chart readouts so digits never jitter.
- **Layout, Navigation & Command Speed:**
  - Asymmetric modular **Bento Grid** (`16px`–`20px` card radii, `16px`–`24px` internal padding, breathing room).
  - Persistent top timeframe control (`Today | Week | Month` segmented pill switcher) where analytics/overviews appear.
  - Raycast/Linear-style keyboard-first shortcuts (`Ctrl/Cmd+K` quick command / task switcher where applicable) and visible keyboard focus rings.

---

## 3. Mapping to Ember V1.1 Screens & Non-Negotiable Scientific Guardrails

### Screen-by-Screen Application
1. **Flexible Session Engine (replaces mandatory 50-minute model)**
   - **Pattern (`uploaded_media_0` Focus card):** Minimalist circular progress/elapsed ring + large `tabular-nums` live timer + concise mode/state pill (`Deep Work`, `Paused`, `Break`) + clean start/pause/break/finish controls.
   - **Rule compliance:** Supports arbitrary session lengths, active vs. break/interruption tracking, multi-session attachment per task, and **never** auto-completes the associated task when finishing a session.

2. **Pre/Post-Session Check-in & Available-Time Planner**
   - **Pattern (`uploaded_media_4` tactile tick-ruler stepper):** Use crisp tick-ruler sliders/steppers (`- value +`) for **Expected Duration**, **Manual Available Time**, **Starting Energy**, **Focus**, and **Difficulty**.
   - **Rule compliance:** Every self-report and optional field MUST provide an explicit **"Not recorded / Skip"** state stored as `NULL` — never defaulted or coerced to `0`.

3. **Task Management & Recommendation View (Local + Google Tasks Read-Only Sync)**
   - **Pattern (Linear/BoardUI clean rows + `transitions.dev` smooth list/panel reveal):** Compact task rows showing source badge (`Google Tasks` vs `Local`), priority, due date, historical session count/duration distribution (`n`, median), and recommendation rationale cards explaining *why* a task fits the manually entered available time and current energy.

4. **Analytics & Experiment Dashboard**
   - **Time Allocation, Planned vs. Actual Duration & Weekly/Monthly Patterns:** Ember-orange column charts (`uploaded_media_0`) and stacked mini-bar charts (`uploaded_media_4`) with `Today | Week | Month` toggle.
   - **Consistency & Data Completeness:** Indigo dot-matrix calendar/heatmap (`uploaded_media_0`) where missing days render as an explicit empty/dashed/unrecorded state — **NEVER as `0`**.
   - **Opportunity Cost & Phone-Usage Exposure:** Horizontal segmented allocation bars with category legend pills (`uploaded_media_4`) breaking down foreground Android app categories and exposure overlap during recorded sessions.

### Strict Scientific & Analytical Integrity Guardrail
> [!IMPORTANT]
> Unlike generic consumer dashboards (such as the demo `78%` figure in `uploaded_media_0`), **Ember V1.1 MUST NEVER invent synthetic "productivity scores", readiness indices, or causal conclusions.**
> - Use descriptive statistics first (median, IQR, mean, SD, counts, distributions).
> - Always display **sample size (`n = ...`)** and **uncertainty / spread** (IQR, range, or confidence/uncertainty indicator) directly on metric cards or tooltips.
> - **Never confuse missing data with zero**: unrecorded energy/focus/outcomes or missing Android usage sync days must remain visibly distinct (`Not recorded` / dashed / `N/A`) from `0`.

### Anti-Slop UI Gate (for S3–S8 Workers, Reviewers & Auditors)
- Zero botsplaining copy, zero decorative `01 //` numbering, zero repetitive subtitle reflex under headings, zero redundant icons on unambiguous buttons, zero fake badges.
- Full keyboard navigation & ARIA semantics (`a11y`), responsive desktop/mobile-width layouts, full Light + Dark mode parity, and `prefers-reduced-motion` compliance (disabling spring/Lottie/digit-flip motion when requested).

### Tech-Stack & Hardware Compatibility
- **Adapt to S0/S2 baseline stack:**
  - If the chosen Ember V1.1 UI is **React / Web / Electron / Tauri**, adopt Tailwind CSS + CSS transition recipes (`transitions.dev` style), `motion/react` (lightweight springs only), and React Aria / Radix primitives directly.
  - If the chosen baseline is **native desktop/mobile (e.g., Flutter, Qt/QML, Kotlin/Android, Python/Tk/Qt)**, translate the exact surface tokens, bento layout proportions, `tabular-nums` typography, tick-ruler controls, dot-matrix completeness grids, and segmented bars natively without forcing an unnecessary stack rewrite.
- **8GB RAM / Intel HD 4400 Host Constraint:** Keep all UI rendering lightweight (CSS transitions, compact SVG/canvas charts). Avoid heavy WebGL shader backgrounds, persistent background dev daemons, or large bundle bloat.
- **Security & Provenance:** Do not install third-party remote skills (`npx skills add ...`), unverified MCP servers, or paid UI kits; implement self-contained components verified inside the isolated Teamwork workspace.
