#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/standalone_offline.sh"
mode=offline
commands=0
sleep() { :; }
device() {
    case "$*" in
        'shell cmd connectivity airplane-mode enable')
            commands=$((commands + 1))
            if [[ $mode == boot ]] && (( commands < 2 )); then return 1; fi ;;
        'shell settings get global airplane_mode_on') echo 1 ;;
        'shell settings get global wifi_on') echo 0 ;;
        'shell settings get global mobile_data')
            if [[ $mode == null ]]; then echo null; else echo 0; fi ;;
        'shell ip -6 route show table all')
            if [[ $mode == default ]]; then echo 'default dev eth0 table 100'; fi ;;
        'shell ip -4 route get 10.0.2.2'|'shell ip -4 route get 1.1.1.1'|'shell ip -6 route get 2606:4700:4700::1111')
            if [[ $mode == transport ]]; then echo 'adb: No route to host' >&2; return 1; fi
            if [[ $mode == alias && $5 == get && $6 == 10.0.2.2 ]]; then echo '10.0.2.2 dev eth0'; return 0; fi
            echo 'RTNETLINK answers: Network is unreachable' >&2; return 2 ;;
        'shell svc wifi disable'|'shell svc data disable'|'shell ip -4 route show table all') ;;
        *) return 99 ;;
    esac
}
standalone_require_offline 1
mode=boot commands=0
standalone_require_offline 2
[[ $commands == 2 ]]
check_failure() {
    local mode=$1 expected=$2
    if standalone_require_offline 1; then
        echo "Accepted unsafe case: $mode" >&2
        exit 1
    fi
    [[ $stage == "$expected" ]]
}
check_failure null 'verify guest mobile data is disabled'
check_failure default 'verify guest IPv4 and IPv6 default route tables'
check_failure alias 'check guest emulator-host alias route'
check_failure transport 'check guest emulator-host alias route'
echo 'Standalone isolation check fixtures passed.'
