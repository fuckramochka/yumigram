#!/usr/bin/env bash
# The single local/Actions entry point for the offline Yumigram QA matrix.
set -euo pipefail
: "${HOST_JUNIT_CLASSPATH:?Set HOST_JUNIT_CLASSPATH to JUnit, Hamcrest and org.json JARs (see Tools/QA-HOST.md)}"
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
java -version
bash Tools/player-tests/run.sh
sh Tools/profile-tests/run.sh
python3 Tools/profile-tests/check_profile_toggle.py
sh Tools/artwork-tests/run.sh
python3 Tools/check_badge_tap.py
python3 Tools/check_badge_accessibility_route.py
python3 Tools/check_badge_contrast.py
python3 Tools/check_badge_motion.py
python3 Tools/check_badge_preview.py
python3 Tools/check_queue_gestures.py
python3 Tools/check_host_modules.py
python3 Tools/check_resource_text.py
python3 Tools/check_yumi_localization.py
bash Tools/run_host_junit.sh
