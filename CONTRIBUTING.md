# Contributing

Issues and pull requests are welcome in English or Portuguese. / Contribuições em português ou inglês são bem-vindas.

## Report your AC model

This is the most useful contribution: the app has only been tested on one model. Open an issue with the **AC model report** form and say what worked and what did not.

Never post your TCL password, email, tokens or device ID.

## Add a language

1. Copy `app/src/main/res/values/strings.xml` to a new folder with the language code, for example `values-es`, and translate it. Leave out the lines marked `translatable="false"`.
2. Add the language name, also marked `translatable="false"`, to `values/strings.xml`.
3. Add one line to `app/src/main/java/app/wristbreeze/Idioma.kt`.

## Send code

- Names and comments in the code are in Portuguese. Contributions in English are fine too.
- Run `./gradlew testDebugUnitTest assembleDebug` before opening a pull request.
- Say whether you tested on a real AC or only with `teste/simulador.py`.
- The app should only send fields that the AC itself reports. This keeps it safe on models nobody has tested.
