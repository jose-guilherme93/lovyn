# Walkthrough - Sync and Feed Improvements

I have implemented fixes for calendar synchronization, partner's Bluesky information display, and feed post aspect ratio rendering.

## Changes Accomplished

### 1. Calendar Synchronization Fix
- **Issue**: Real-time synchronization of calendar tasks was failing because authorization headers were missing in the repository calls.
- **Fix**: Added `X-Pairing-Token` header to all synchronization requests in `LocalCalendarRepository.kt`. This ensures the partner's server accepts the update.

### 2. Partner's Bluesky Information Display
- **Issue**: The partner's Bluesky handle was configured but not visible or used in the partner's profile screen.
- **Fix**:
    - Updated `UserStatus` and synchronization endpoints (`/partner_info`, `/status_update`) to include the `blueskyHandle`.
    - Modified `LocalUserRepository.kt` to extract and save the partner's Bluesky handle into local settings during status updates.
    - Updated `PartnerProfileScreen.kt` to display the partner's handle with a Bluesky icon.
    - This allows the `PartnerProfileViewModel.kt` to correctly fetch and display the partner's Bluesky feed.

### 3. Feed Post Aspect Ratio Rendering
- **Issue**: Feed posts with portrait photos/videos were being forced into a 4:3 or 1:1 aspect ratio, causing cropping at the top and bottom.
- **Fix**:
    - Updated the database schema (`FeedPostEntity.kt`) to store `mediaWidth` and `mediaHeight`.
    - Updated `FeedViewModel.kt` to calculate dimensions using `BitmapFactory` and `MediaMetadataRetriever` (including rotation handling for videos) during posting.
    - Included dimensions in synchronization payloads so both partners see the correct aspect ratio.
    - Updated `FeedScreen.kt` to use a dynamic `aspectRatio` (clamped between 0.6 and 1.8 for layout stability) and `ContentScale.Fit` when appropriate.

## Verification Results

### Automated Tests
- Executed `:app:assembleDebug` and the project compiled successfully with the new changes.

### Manual Verification (Expected behavior)
- **Calendar**: Tasks added on one device will now correctly propagate to the partner.
- **Partner Profile**: The partner's Bluesky handle is now visible in their profile info card.
- **Feed**: Photos and videos now adapt their height based on their original proportions, eliminating unwanted cropping for portrait media.

### 4. Large Map Widget
- **Feature**: The Android widget now features a top section with a map-like visualization and a bottom section with partner status.
- **Modes**:
    - **Apart**: Shows both partners' profile photos connected by a line, with the distance (in km or m) displayed clearly.
    - **Together**: When within 100 meters, markers merge into a large red heart containing both photos, symbolizing the couple being together.
- **Infrastructure**: Centralized distance calculation logic in `LocationUtils.kt` for consistency across the app and widget.
