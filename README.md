# DeferIT — Android Exam Deferral Platform

DeferIT is a Kotlin-based Android application designed to streamline exam-deferral requests. Students can submit requests, while faculty, proctors, and administrators use role-specific workflows to review requests and coordinate exam scheduling. The application also includes an interactive campus wayfinding experience.

> **Project note:** This README describes the project at a portfolio level

## Project overview

- **Platform:** Android
- **Primary language:** Kotlin
- **Android UI:** Jetpack Compose and XML-based layouts
- **Backend:** Firebase Authentication and Firebase Realtime Database
- **3D / navigation module:** Unreal Engine 5.5, Blueprints, Navigation System (NavMesh)
- **3D asset pipeline:** Blender and a custom Blender Python add-on
- **Android integration:** Unreal module packaged as an Android Archive (AAR)

## Application architecture

The application provides role-based experiences for students, faculty, proctors, and administrators. A user's role is stored in the Firebase Realtime Database and is used by the app to determine the appropriate application experience after authentication.

The Android application is written in Kotlin. The project uses both Jetpack Compose and XML-based Android UI, with shared UI components and screen-specific components used to organize the interface.
[Developer Guide](https://docs.google.com/document/d/1M2jZCl4ICLA_fTOoaAmZzZPiG7oKm4E09sTtEtOSJCQ/edit?usp=sharing)

### Backend and data layer

**My contribution — Backend Developer**

I designed and implemented the Firebase Realtime Database data layer. The data structures I worked on covered core application entities, including:

- Users and role information
- Exams
- Rooms
- Tests
- Database

I also helped teammates understand and integrate Firebase services within Android Studio, including the relationship between Firebase Authentication and the Realtime Database.

The team's developer guide describes the app's broader flow using authentication/session handling, role-based routing, ViewModels, and database access components. Exact implementation details should be checked against the current source code before being treated as a complete architecture reference.

## Interactive campus navigation

**My contribution — Sole 3D Developer**

I independently developed the interactive 2D/3D campus map module in Unreal Engine 5.5 using Blueprints. I also personally packaged the Unreal module as an Android Archive (AAR) and integrated that AAR into the Android application.

### Navigation and interaction

The navigation experience includes:

- Selecting a destination from the map interface
- Computing routes through Unreal Engine's Navigation System (NavMesh)
- Displaying the calculated route using spline-based path visualization
- Supporting 2D and 3D navigation presentation modes

The public project description intentionally avoids publishing exact room locations or detailed internal floor-plan information.

### 3D asset pipeline and optimization

The map environment was modelled in Blender using authorized architectural reference material. The model was optimized from approximately **73,000 vertices to 20,000 vertices**, reducing geometry while retaining the information needed for the navigation experience.

### Custom Blender add-on: `AddText.py`

I wrote a custom Blender Python add-on named `AddText.py` to automate the placement and management of **137 map labels**. The tool supported batch label creation and consistent label placement and presentation, reducing repetitive manual work during map preparation.

## My responsibilities

- Designed and implemented the Firebase Realtime Database data layer.
- Developed the interactive 3D map as the project's sole 3D developer.
- Built map interactions and route visualization with Unreal Engine Blueprints and NavMesh.
- Modelled and optimized the 3D environment in Blender.
- Created the `AddText.py` Blender automation add-on.
- Personally packaged the Unreal module into an Android AAR and integrated it into the Android application.
- Worked across both Jetpack Compose and XML-based Android UI.

## Technology stack

| Area | Technologies |
|---|---|
| Android development | Kotlin, Android Studio, Jetpack Compose, XML layouts |
| Backend | Firebase Realtime Database, Firebase Authentication |
| 3D and interaction | Unreal Engine 5.5, Blueprints, Navigation System (NavMesh), spline-based route rendering |
| Modelling and tooling | Blender, Python, custom Blender add-on |
| Android module integration | Android Archive (AAR) |

## Repository and setup notes

This README is a project overview, not a complete reproducible setup guide. Before adding setup instructions, confirm the current repository's:

- Gradle and Android Gradle Plugin versions
- Android application ID and minimum/target SDK levels
- Firebase project setup and database rules
- Required Unreal Engine version and Android packaging configuration
- AAR module location and integration configuration

Never commit `google-services.json`, service-account keys, signing credentials, passwords, private test-account data, or production database exports. Use a separate development Firebase project and appropriately restricted database rules.

## Acknowledgements

DeferIT was developed as a team project. The responsibilities listed above describe my individual contributions; the complete application was produced collaboratively.
