# Urgat Mobile App – Writing Journeys

## Overview

Journeys are natural-language end-to-end tests run by an AI agent on a device or emulator.
See https://developer.android.com/studio/gemini/journeys

- Location: `app/src/journeysTest/<flow_name>.journey.xml` (snake_case file names).
- Android Studio Rabbit 3+ and Android CLI need no Gradle setup. Older Studio versions (Studio Labs) run them as the `journeysTest` AGP test suite in `app/build.gradle.kts` (debug variant).
- Run from Android Studio (**Run Journey with Agent**), via Android CLI with a terminal agent, or with `scripts/run_journeys.sh` (`-smoke` runs the `SMOKE_JOURNEYS` listed there, which the release script runs).

## File format

```xml
<?xml version="1.0" encoding="utf-8"?>
<journey name="Human readable name">
    <description>What the flow covers and which data it creates/removes.</description>
    <actions>
        <action>One action, followed by the expected outcome.</action>
    </actions>
</journey>
```

## Conventions

1. Data independence: never rely on pre-existing or sample data. Each journey creates its own data and deletes it at the end.
2. Prefix every created value with `Journey` (e.g. `Journey buy milk`) so it can't collide with real data and leftovers are easy to spot.
3. Don't add a "launch app" step; the app is already in the foreground on the Library > Todos screen.
4. Reference UI by its visible text from `app/src/main/res/values/strings.xml` (e.g. 'Add', 'Save', 'Delete', 'Menu') and quote it.
5. Put the success criteria in the same step: "Tap 'Save'. The app should return to the Todos list and show ...".
6. Assert on specific items, not counts — counting is unreliable for the agent.
7. Allow for formatting differences in numbers (e.g. `42` vs `42.0`, `3,210.00`).
8. Avoid the system file picker (Export / Import folder); use "Enter data manually" for import flows.
9. Only tap, long-press, type and swipe/scroll are supported; no multi-finger gestures.
10. On a fresh install the system asks for the notification permission on first launch. Handle it in the first step ("If a system dialog asks to allow notifications, tap 'Allow'") of journeys that may run first.
11. Copy empty-state and error texts from `strings.xml`, don't paraphrase (e.g. 'You have no notes!').
12. Keep journeys lean: every step costs about 3 Gemini calls (~9s each, journeys run one after another) and each call can time out on Google's side. Combine simple sub-actions into one step (tap 'Add', type, tap 'Save') and extend the existing journey of a screen instead of adding a new one for the same screen.

## App navigation cheat sheet

- Bottom navigation: Library (Todos, Notes), Finance (Expenses, Investments, Trades, Savings, Budgets, Monthly report — only when a budget exists, Watchlist, FI/RE), Car (Fuel consumption, Car maintenance), Wellbeing.
- Drawer ('Menu' icon): Data > Export, Import; Help > About; Debug > Sample data (debug builds only).
- Import > 'Enter data manually': one tab per entity (Expenses … Budgets, 'Todo', 'Notes', Watchlist, Fuel consumption, Car maintenance, Weights); the tab row scrolls horizontally.
- Add: 'Add' floating action button on the current tab. Edit: tap the item. Delete: 'Delete' icon in the edit screen's top app bar (no confirmation dialog).
- Add forms may pre-fill last-used values (e.g. currency, category, car name, fuel type, trade name). Tell the agent to clear them before typing or before checking validation.
- Filter menus show counts next to options (e.g. 'Debit (1)'); refer to the option by name and mention the count may be present. Filters are persisted, so reset them to 'All' before the journey ends.
- The expenses list shows costs with a minus sign (an amount of 500 is shown as -500.00 EUR) and debits without one.
- Watchlist asset names are shown in upper case in the list (e.g. 'JOURNEY GOLD'). Investment and watchlist prices come from the network; don't assert on them.

## When adding a new feature

Add or update a journey covering its main create/edit/delete flow, and update the cheat sheet above if navigation changes.
