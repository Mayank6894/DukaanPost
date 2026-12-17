# DukaanPost (Android)

DukaanPost is an AI-powered marketing assistant built with Kotlin, Jetpack Compose, Material Design 3, and Firebase for small businesses and local shop owners.

## Features

- **AI Campaign Studio**: Generate platform-tailored marketing posts for WhatsApp, Instagram, Facebook, Google Business Profile, and SMS/Flyers in English, Hinglish, or Hindi using Firebase AI Logic (`gemini-4-hydrogen` with automatic `gemini-3.5-flash-lite` failover).
- **Photo-to-Post Multimodal AI**: Pick a product photo with the zero-permission Android Photo Picker (`PickVisualMedia`) so Gemini crafts offers and captions directly from your product image.
- **Weekly Campaign Ideas**: One-tap AI brainstorming of 3 tailored promotional ideas for your store category.
- **Shareable Poster Studio**: Customize offer badges, headlines, calls to action, and color themes (`Terracotta`, `Saffron`, `Indigo`, `Emerald`) and export high-resolution PNG posters via the Android Share Sheet.
- **Saved Campaigns & Dukaan Brand Kit**: Cloud-synced shop profile and saved posts library backed by Cloud Firestore with Google Sign-In via Jetpack Credential Manager.
