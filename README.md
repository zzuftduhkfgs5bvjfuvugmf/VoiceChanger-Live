# VoiceChanger Live

Native Android starter app for live microphone monitoring with a basic pitch/speed control.

## Requirements
- Android Studio (current stable)
- JDK 17
- Android SDK 35

## Build
Open this repository in Android Studio and let Gradle sync. Run the `app` configuration on an Android device. Grant microphone permission when prompted.

## Current scope
- Microphone capture and speaker/headphone monitoring
- Start/stop control
- Basic playback pitch/speed adjustment

Use headphones to reduce acoustic feedback. This app changes only its own audio monitor output; it does not modify regular phone calls or audio in other apps. The current pitch control uses Android playback parameters and is a prototype, not a high-quality pitch-shifting DSP engine.
