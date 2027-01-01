# B08 — ABI та 16 KB аудит

Статус: частково, без APK/device verification. Source/build audit у робочому дереві `optimization` (поточний базовий commit `c350160e9`).

## Встановлені межі

- `TMessagesProj/build.gradle` задає `ndk { abiFilters "arm64-v8a" }`. Це найсильніший доказ ABI для цього app module; реальні variant outputs окремо не зібрані.
- `.github/workflows/build.yml` називає релізний артефакт `Yumigram-arm64-v8a` і перевіряє APK entries для `lib/arm64-v8a/...`. Python SDK також збирається як arm64-v8a.
- `TMessagesProj/jni/prebuild/common.sh` та `build_rust_bundle.sh` знають arm64-v8a, armeabi-v7a, x86_64 та x86. Це можливості native build scripts, не підтвердження app flavor підтримки цих ABI.
- У `TMessagesProj/jni/CMakeLists.txt` `twidget` і основний native target отримують `-Wl,-z,max-page-size=16384`; основний target також `-Wl,-z,common-page-size=16384`.
- `TMessagesProj_App`, `_AppStandalone`, `_AppHuawei` і `_AppHockeyApp` мають закоментовану опцію `ANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON`. Коментар не є доказом потрібного NDK/AGP/package alignment.
- Знайдений окремий `Tools/build_exterahook.sh` з max-page-size прапорцем. Він не доводить alignment усіх packaged ELF.
- Пошук не виявив repo gate, який перебирає всі APK ELF PT_LOAD сегменти і перевіряє ZIP alignment кожної `.so`. Немає зібраного APK/ELF і 16 KB пристрою; фактичну сумісність не підтверджено.

## Що лишилося для DoD

1. Зафіксувати точну матрицю застосункових flavors/build types та ABI з Gradle variant API або реальних APK outputs. Не поширювати чотири ABI зі скриптів на реліз без такого доказу.
2. На кожному підтримуваному output пройти всі `lib/<abi>/*.so`: ELF machine/class, GNU build ID, SONAME/NEEDED, PT_LOAD `p_align`/offset-vaddr compatibility; перевірити APK ZIP entry alignment відповідним Android build-tools `zipalign` із 16 KB page-size режимом.
3. Перевірити всі зовнішні та prebuilt `.so`, а не лише власні `tmessages`/`twidget`; зберегти tool versions і артефакт digest.
4. Зібрати/запустити supported flavor на 16 KB Android device/emulator та записати `getconf PAGESIZE`, install/launch/native-load smoke. Зараз `adb devices -l` порожній.
5. Додати CI gate тільки після визначення точних supported artifacts/tools. Поточні linker flags не замінюють package-level перевірку й runtime smoke.

## Команди для майбутнього receipt

```sh
./gradlew :TMessagesProj:tasks --all
./gradlew :TMessagesProj:assemble<Variant>
zipalign -c -P 16 -v 4 path/to/app.apk
unzip -Z1 path/to/app.apk | awk '/^lib\/.*\.so$/ {print}'
llvm-readelf -h -n -d -lW extracted/lib.so
adb shell getconf PAGESIZE
```

`<Variant>` має бути замінений на підтверджений AGP variant. Не запускати як доказ сумісності, доки не збережені точні APK, build-tools/NDK версії та output logs. `llvm-readelf` команду повторювати для кожної packaged бібліотеки й аналізувати PT_LOAD alignment, а не тільки exit status.

Наразі це audit/report, не B08 completion. Тести чи build не запускалися.
