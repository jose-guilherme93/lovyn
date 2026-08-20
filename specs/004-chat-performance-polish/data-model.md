# Data Model: Chat Scroll Jank & Media Rendering Fixes

No data model changes required. All fixes are in the UI rendering layer and async dispatch within existing ViewModel/Composable patterns.

## Justification

- **No new entities**: The issue is recomposition cost, not missing data.
- **No new fields**: `MessageEntity` already has all needed fields (`mediaUrl`, `audioWaveform`, `thumbnailBase64`, etc.).
- **No new tables**: FTS search was already added in the previous spec.
- **No migration needed**: Database schema remains unchanged; no version bump required.

## What Changes Instead

1. ViewModel state flow emissions are debounced (same types, same Flow, new operator).
2. Composable parameters are memoized (same types, same composable signatures, new `remember` wrappers).
3. Audio state collection moves from per-item to per-screen (same StateFlows, different collection point).
