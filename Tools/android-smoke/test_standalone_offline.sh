#!/usr/bin/env bash
# Pure shell fixture, no APK, no real ADB and no network.
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/standalone_offline.sh"
mode=offline
commands=0
unplug_calls=0
dummy_calls=0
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
        'shell ip -4 route show table all')
            if [[ $mode == read_error ]]; then return 3; fi
            if [[ $mode == dummy* ]]; then
                if [[ $mode != dummy_first* ]] && (( unplug_calls == 0 )); then echo 'default via 10.0.2.2 dev eth0'; fi
                if (( dummy_calls == 0 )) || [[ $mode == dummy_retained ]]; then
                    if [[ $mode == dummy_gateway ]]; then
                        echo 'default via 192.0.2.1 dev dummy0 table 1003'
                    else echo 'default dev dummy0 table 1003 scope link'; fi
                    if [[ $mode == dummy_first_unknown ]]; then echo 'default dev en7 table 1007'; fi
                fi
                return 0
            fi
            if [[ $mode == unplug || $mode == plugged || $mode == production || $mode == tcp || $mode == privilege || $mode == wrong_uid || $mode == command_failed || $mode == route_returned ]] &&
                (( unplug_calls == 0 )); then
                echo 'default via 10.0.2.2 dev eth0 proto dhcp table 1019'
            elif [[ $mode == route_returned ]]; then
                echo 'default via 10.0.2.2 dev wlan0 table 1019'
            fi ;;
        'shell ip -6 route show table all')
            if [[ $mode == default ]]; then echo 'default dev wlan0 table 100'; fi
            if [[ $mode == dummy* ]] &&
                { (( dummy_calls == 0 )) || [[ $mode == dummy_retained ]]; }; then
                if [[ $mode == dummy_other_table ]]; then
                    echo 'default dev dummy0 table 1004 metric 1024 pref medium'
                else echo 'default dev dummy0 table 1003 metric 1024 pref medium'; fi
            fi ;;
        'shell ip -4 route get 10.0.2.2'|'shell ip -4 route get 1.1.1.1'|'shell ip -6 route get 2606:4700:4700::1111')
            if [[ $mode == dummy_first_route_get ]]; then echo 'reachable'; return 0; fi
            if [[ $mode == transport ]]; then echo 'adb: No route to host' >&2; return 1; fi
            if [[ $mode == alias && $5 == get && $6 == 10.0.2.2 ]]; then echo '10.0.2.2 dev eth0'; return 0; fi
            echo 'RTNETLINK answers: Network is unreachable' >&2; return 2 ;;
        'shell id -u')
            if [[ $mode == wrong_uid ]]; then echo 0; else echo 2000; fi ;;
        'shell getprop ro.kernel.qemu'|'shell getprop ro.boot.qemu')
            if [[ $mode == tcp ]]; then echo 0; else echo 1; fi ;;
        'shell getprop ro.build.version.sdk') echo 30 ;;
        'shell getprop ro.product.cpu.abi') echo x86_64 ;;
        'shell getprop ro.build.type')
            if [[ $mode == production ]]; then echo user; else echo userdebug; fi ;;
        'shell getprop ro.debuggable') echo 1 ;;
        'shell /system/xbin/su 0 /system/bin/id -u')
            if [[ $mode == privilege ]]; then return 1; else echo 0; fi ;;
        'shell /system/xbin/su 0 /system/bin/ip link set dev eth0 down')
            if [[ $mode == command_failed ]]; then return 1; fi
            unplug_calls=$((unplug_calls + 1));;
        'shell /system/xbin/su 0 /system/bin/ip -d link show dev dummy0')
            [[ $dummy_calls == 0 && $commands -ge 1 ]] || return 98
            if [[ $mode == dummy_first* ]]; then [[ $unplug_calls == 0 ]] || return 98
            else [[ $unplug_calls == 1 && $commands -ge 2 ]] || return 98; fi
            if [[ $mode == dummy_read_error ]]; then echo private-device-detail >&2; return 3; fi
            if [[ $mode == dummy_peer ]]; then printf '3: dummy0@if2: <BROADCAST>\n    dummy\n'; return 0; fi
            if [[ $mode == dummy_multi ]]; then printf '7: en0: <UP>\n    dummy\n'; fi
            if [[ $mode == dummy_wrong_index ]]; then echo '5: dummy0: <BROADCAST,NOARP,UP>'
            else echo '3: dummy0: <BROADCAST,NOARP,UP>'; fi
            if [[ $mode == dummy_link_fake ]]; then echo '    veth'; else echo '    dummy'; fi ;;
        'shell /system/xbin/su 0 /system/bin/ip link set dev dummy0 down')
            dummy_calls=$((dummy_calls + 1));;
        'shell svc wifi disable'|'shell svc data disable') ;;
        *) printf 'Unexpected fixture command: %s\n' "$*" >&2; return 99 ;;
    esac
}
standalone_require_offline 1
mode=boot commands=0
standalone_require_offline 2
[[ $commands == 2 ]]
mode=unplug unplug_calls=0
standalone_require_offline 2 qemu-api30-eth0
[[ $unplug_calls == 1 ]]
check_failure() {
    local mode=$1 expected=$2 allow=${3:-never} expected_unplugs=${4:-0}
    unplug_calls=0
    if standalone_require_offline 2 "$allow"; then
        echo "Accepted unsafe case: $mode" >&2
        exit 1
    fi
    [[ $stage == "$expected" && $unplug_calls == "$expected_unplugs" ]] || {
        printf 'Failed fixture %s (%s, %s attempts)\n' "$mode" "$stage" "$unplug_calls" >&2
        exit 1
    }
}
check_failure null 'verify guest mobile data is disabled'
check_failure read_error 'read guest IPv4 and IPv6 default route tables' qemu-api30-eth0
check_failure default 'default route remains in the disposable guest' qemu-api30-eth0
check_failure plugged 'default route remains in the disposable guest'
check_failure production 'verify disposable API 30 debug guest and unprivileged ADB' qemu-api30-eth0
check_failure tcp 'verify disposable API 30 debug guest and unprivileged ADB' qemu-api30-eth0
check_failure wrong_uid 'verify disposable API 30 debug guest and unprivileged ADB' qemu-api30-eth0
check_failure privilege 'check per-command debug guest privilege' qemu-api30-eth0
check_failure command_failed 'unplug disposable virtual Ethernet' qemu-api30-eth0
check_failure route_returned 'default route remains in the disposable guest' qemu-api30-eth0 1
check_failure alias 'check guest emulator-host alias route'
check_failure transport 'check guest emulator-host alias route'
raw=$'default via 192.0.2.49 dev eth0 table 123\n  unicast default via 2001:db8::face dev wlan1 table 18\ndefault dev private-device'
[[ $(qa_guest_route_summary "$raw") == 3/eth0/wifi/other ]]
[[ $(qa_guest_route_summary $'default dev eth9\ndefault dev rmnet_data0') == 2/other-ethernet/cellular ]]
[[ $(qa_guest_route_summary $'unreachable default dev lo\n192.0.2.0/24 dev eth0') == 0 ]]
mode=route_returned unplug_calls=0
! standalone_require_offline 2 qemu-api30-eth0
[[ $isolation_detail == 'IPv4=1/wifi; IPv6=0; eth0-down=yes; dummy-down=no' ]]
echo 'Disposable Android isolation: 15 offline/route/privilege fixtures and 4 sanitized route assertions passed.'

mode=dummy unplug_calls=0 dummy_calls=0
standalone_require_offline 3 qemu-api30-eth0
[[ $unplug_calls == 1 && $dummy_calls == 1 ]]
for mode in dummy_gateway dummy_other_table dummy_link_fake dummy_wrong_index dummy_read_error dummy_peer dummy_multi dummy_retained; do
    unplug_calls=0 dummy_calls=0
    ! standalone_require_offline 3 qemu-api30-eth0
    case "$mode" in
        dummy_link_fake|dummy_peer|dummy_multi)
            [[ $stage == "unrecognized API 30 netd sentinel kernel interface evidence" ]];;
        dummy_wrong_index)
            [[ $stage == "API 30 netd sentinel route table and kernel ifindex mismatch" ]];;
        dummy_read_error)
            [[ $stage == "read API 30 netd sentinel kernel interface (scoped su)" ]]
            [[ $isolation_detail != *private-device-detail* ]];;
    esac
    if [[ $mode == dummy_retained ]]; then [[ $dummy_calls == 1 ]]
    else [[ $dummy_calls == 0 ]]; fi
done
echo "Verified netd sentinel: 9 fixtures (disappears, gateway, mismatched table, veth, index, read failure, peer name, multiple devices, retained)"

mode=dummy_first unplug_calls=0 dummy_calls=0
standalone_require_offline 2 qemu-api30-eth0 || {
    printf 'Dummy-only regression: %s (%s)\n' "$stage" "$isolation_detail" >&2
    exit 1
}
[[ $unplug_calls == 0 && $dummy_calls == 1 ]]
mode=dummy_first_route_get unplug_calls=0 dummy_calls=0
! standalone_require_offline 2 qemu-api30-eth0
[[ $unplug_calls == 0 && $dummy_calls == 1 && $stage == "check guest emulator-host alias route" ]]
mode=dummy_first_unknown unplug_calls=0 dummy_calls=0
! standalone_require_offline 2 qemu-api30-eth0
[[ $unplug_calls == 0 && $dummy_calls == 0 && $stage == "default route remains in the disposable guest" ]]
mode=dummy_first unplug_calls=0 dummy_calls=0
! standalone_require_offline 2 never
[[ $unplug_calls == 0 && $dummy_calls == 0 && $stage == "default route remains in the disposable guest" ]]
echo "Dummy-only startup: 4 fixtures (successful isolation, reachable route-get, additional unknown default, unapproved mode)"
