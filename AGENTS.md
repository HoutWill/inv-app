# Project Architecture & Design Rules

## Project Knowledge (Read & Maintain)

- **Read `PROJECT.md` first** before making changes. It is the source of truth for current product scope, architecture, data model, routes, WIP state, and known gaps.
- **Update `PROJECT.md` in the same change** whenever you modify behavior, screens/routes, schema/entities/migrations, build setup, or known gaps. Add a changelog entry and refresh the "Last updated" date.
- Keep `AGENTS.md` and `GEMINI.md` identical when editing project rules.

## UI Design Rules

### 1. Modal & Popup Standard: Always Use Swipe-Up Modal Bottom Sheets
- **MANDATORY**: Never use center-floating popup dialogs (`AlertDialog` or centered `Dialog(...) { Card { ... } }`) for user input, creation forms, editors, restock/movement forms, or operational workflows.
- **STANDARD PATTERN**: All modals must swipe up from the bottom using Material 3 `ModalBottomSheet`:
  - **State**: `val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)`
  - **Drag Handle**: Include a clean top drag handle (`BottomSheetDefaults.DragHandle(...)`).
  - **Shape**: Rounded top corners (`RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)`).
  - **Padding**: Handle `Modifier.navigationBarsPadding().imePadding()` so keyboards never obscure inputs or action buttons.
  - **Dismissal**: Smooth animated swipe-down dismissal and backdrop scrim tap dismissal.
  - **Styling**: Consistent with app theme tokens (`AppDarkSurface` / `AppDarkCard` in dark mode, `Color.White` / `Color(0xFFF8FAFC)` in light mode, primary accent `AppPrimary` #7871F8).

## Device & Testing Target Rules

### 1. Allowed Test Devices
- **Primary Emulator**: Test on **Medium Phone API** (`Medium_Phone_API_36.1`, preferring `emulator-5556`).
- **Target Brand**: Test on **Xiaomi** devices (physical Xiaomi devices connected via ADB or Xiaomi screen profiles).
- **Fallback**: Per user instruction (2026-12-25), if neither `emulator-5556` nor a Xiaomi device is connected, target whichever Android emulator/device is currently available (including `emulator-5554`), always passing `-s <serial>` explicitly for ADB operations.
