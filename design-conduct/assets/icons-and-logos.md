# Assets: Icons, Brand Logos & Drawable Inventory

PiggyUI bundles **`261` drawables** under `app/src/main/res/drawable/` plus adaptive mipmaps under `res/mipmap-*/`, resolved at runtime through static resource lookups, `LogoHelper.kt`, `AppIconHelper.kt`, and Coil CDN fallbacks (`[code]`).

## 1. Financial Institution & Wallet Logos (`LogoHelper.kt`)
- **Inventory (`149` drawables)**: `144` WebP bitmaps (`logo_*.webp`) + `5` vector XMLs (`logo_{citibank,ebank,mashreq,suez_canal,united_bank}_vector.xml`) spanning Egypt (NBE, Banque Misr, CIB, QNB, InstaPay, Vodafone Cash, Orange Cash, e&, Telda), MENA, Europe, North America, APAC, and Africa (`[code] ui/LogoHelper.kt:22-174`).
- **Resolution Pipeline (`LogoHelper.kt:182-493`)**:
  1. `getProviderDrawableRes(providerName)` performs case-insensitive keyword matching (EN + Arabic aliases).
  2. `getBrandConfig(providerName, accountType)` returns `BrandConfig(initials, brandColor, drawableRes)` for bespoke brand swatches (`#E60000` Vodafone, `#FF7900` Orange, `#005B41` NBE, etc.).
  3. Rendering prefers local `drawableRes` (`ContentScale.Crop`), falls back to Coil `SubcomposeAsyncImage(onlineUrl)` with `MonogramBadge` loading/error slots, and finally renders `MonogramBadge` (`11.sp FontWeight.Black` white initials on `brandColor`) (`[code] ui/LogoHelper.kt:429-493`).

## 2. Mascot & Emotional Feedback Artwork
- **Reaction Avatars (`6` files)**: `ic_piggy_{happy,lost,panic,sad,success,worried}` (used across `RateAppView`, empty states, and feedback views). *Weight note*: `ic_piggy_sad.jpg` (`840 KB` JPG) is heavily unoptimized compared to the WebP set (`13–29 KB`) (`[code]`).
- **Onboarding & Editorial Illustrations (`19` `img_*` + `auth_illustration_*`)**:
  - `img_settings_{backup,feedback,language,rate,restore,security}.webp` (`SettingsScreen`, `BackupSettingsView`, drawer).
  - `img_piggy_{balloons_pose,hello,pool,shades_flame,track}.webp` (`OnboardingScreen`, showcases).
  - `img_relatable_{accounts,debt,emergency}.webp`, `img_no_goals.webp`, `img_pending_empty.webp`, `img_streak_mascot_new.jpg`, `img_app_logo.png`, `img_update_checkmark.png`, `auth_illustration_1783784211319.webp` (`[code]`).

## 3. Navigation, Chrome & Domain Vectors
- **Persistent Nav & Shortcuts (`9` files)**: `ic_nav_{home,accounts,goals,loans,ai,analytics}.xml` (`FloatingNavBar`), `ic_shortcut_{add_transaction,analytics,goals}.xml` (`[code]`).
- **Domain Vectors**: `ic_chat_{check,delete,new,pin}.xml`, `ic_asset_{certificate,gold,silver}.xml`, `ic_service_{subscriptions,wealth}.xml`, `ic_eye_{open,closed}.xml`, `ic_arrow_back.xml`, `ic_streak_freeze.xml`, `ic_notification.xml`, `ic_splash_logo.xml`, `ic_splash_logo_scaled.xml` (`[code]`).
- **Attribution & Flags (`12` files)**: `ic_logo_{cnbc,facebook,friend,gallup,google_play,influencer,other,pwc,search,tiktok,youtube}` + `ic_cnbc_peacock.xml` + `ic_flag_{eg,sa,us}.jpg` (`LanguageSelectionScreen`, `HearAboutUsScreen`) (`[code]`).
- **Widget & Card Surfaces (`12` XML + `14` PNG)**: `bg_{financial_rings_widget,goals_widget,heatmap_widget,goal_item,speech_bubble,widget_card,widget_pill,streak_day_*}.xml`, `demo_*.png` (`9`), `streak*.png` (`3`), `piggy_pro.png`, `checked_toolcaling.png`, `files.png`, `chat.png` (`[code]`).

## 4. Selectable Launcher App Icons (`AppIconHelper.kt`)
- **Variant Keys (`AppIconHelper.kt:11-30`)**: `haa`, `weird`, `classic`, `wow`, `search`, `swim` mapped via `AVAILABLE_ICONS` to `R.drawable.{haa,weird,classic,wow,search_logo,swim_logo}` (`[code]`).
- **Switch Mechanism (`AppIconHelper.kt:32-73`)**: Enables the chosen `MainActivity<Variant>` launcher `<activity-alias>` and disables the remaining 5 via `PackageManager.setComponentEnabledSetting(..., DONT_KILL_APP)`, then restarts the task (`[code]`).

## 5. External CDN Assets
- Subscription catalog company icons & domain previews fetch dynamically via `buildLogoDevUrl` and currency ISO country flags via `flagcdn.com` inside `SubscriptionsScreen.kt` (`[code] ui/SubscriptionsScreen.kt:1604-5016`).
