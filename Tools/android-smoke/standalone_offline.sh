# Shared by the disposable Standalone and picker runners. Call only after each
# runner has verified its fresh AVD's unique console identity. device() is pinned.
qa_guest_has_default_route() {
    grep -Eq '^[[:space:]]*((unicast )?default)([[:space:]]|$)' <<<"$1"
}

qa_guest_unplug_emulated_ethernet() {
    local value
    # The only mutable interface is the stock x86_64 API 30 user's disposable
    # virtual Ethernet. ADB remains on the emulator's separate host loopback.
    stage="verify disposable API 30 debug guest and unprivileged ADB"
    value=$(device shell id -u 2>/dev/null) && [[ "${value//$''/}" == 2000 ]] || return 1
    value=$(device shell getprop ro.kernel.qemu 2>/dev/null) || return 1
    if [[ "${value//$''/}" != 1 ]]; then
        value=$(device shell getprop ro.boot.qemu 2>/dev/null) && [[ "${value//$''/}" == 1 ]] || return 1
    fi
    value=$(device shell getprop ro.build.version.sdk 2>/dev/null) && [[ "${value//$''/}" == 30 ]] || return 1
    value=$(device shell getprop ro.product.cpu.abi 2>/dev/null) && [[ "${value//$''/}" == x86_64 ]] || return 1
    value=$(device shell getprop ro.build.type 2>/dev/null) && [[ "${value//$''/}" == userdebug ]] || return 1
    value=$(device shell getprop ro.debuggable 2>/dev/null) && [[ "${value//$''/}" == 1 ]] || return 1

    # The pinned Google APIs r16 image has shell-owned group permission for su.
    # Keep ADB itself unprivileged: elevate only two short single commands.
    stage="check per-command debug guest privilege"
    value=$(device shell /system/xbin/su 0 /system/bin/id -u 2>/dev/null) &&
        [[ "${value//$''/}" == 0 ]] || return 1
    stage="unplug disposable virtual Ethernet"
    device shell /system/xbin/su 0 /system/bin/ip link set dev eth0 down >/dev/null 2>&1 || return 1
    stage="confirm guest ADB remains unprivileged"
    value=$(device shell id -u 2>/dev/null) && [[ "${value//$''/}" == 2000 ]]
}

standalone_no_route() {
    local output
    if output=$(device shell ip "$1" route get "$2" 2>&1); then
        return 1
    fi
    # A transport error such as "adb: ... No route to host" is not evidence.
    grep -Eqi '^RTNETLINK answers: (Network is unreachable|No route to host)[[:space:]]*$' <<<"$output"
}

standalone_offline_attempt() {
    local value ipv4 ipv6
    # boot_completed may precede Android system services. Retry idempotently;
    # suppress raw device output, and never trust a failed read.
    stage="apply guest airplane mode and radio disable"
    device shell cmd connectivity airplane-mode enable >/dev/null 2>&1 &&
        device shell svc wifi disable >/dev/null 2>&1 &&
        device shell svc data disable >/dev/null 2>&1 || return 1

    stage="verify guest airplane mode"
    value=$(device shell settings get global airplane_mode_on 2>/dev/null) &&
        [[ "${value//$'\r'/}" == 1 ]] || return 1
    stage="verify guest Wi-Fi is disabled"
    value=$(device shell settings get global wifi_on 2>/dev/null) &&
        [[ "${value//$'\r'/}" == 0 ]] || return 1
    stage="verify guest mobile data is disabled"
    value=$(device shell settings get global mobile_data 2>/dev/null) &&
        [[ "${value//$'\r'/}" == 0 ]] || return 1

    stage="read guest IPv4 and IPv6 default route tables"
    ipv4=$(device shell ip -4 route show table all 2>/dev/null) &&
        ipv6=$(device shell ip -6 route show table all 2>/dev/null) || return 1
    local tables="$ipv4"$'\n'"$ipv6"
    if qa_guest_has_default_route "$tables"; then
        stage="default route remains in the disposable guest"
        if [[ $allow_unplug == qemu-api30-eth0 && $unplugged == no ]] &&
           grep -Eq '^[[:space:]]*((unicast )?default)([[:space:]]+[^[:space:]]+)*[[:space:]]+dev[[:space:]]+eth0([[:space:]]|$)' <<<"$tables"; then
            qa_guest_unplug_emulated_ethernet || return 2
            unplugged=yes
            stage="waiting for the guest Ethernet route to disappear"
        fi
        # Observe both clean route tables in a subsequent read; never pass on
        # command exit alone or when a different default route is retained.
        return 1
    fi
    stage="check guest emulator-host alias route"
    standalone_no_route -4 10.0.2.2 || return 1
    stage="check guest public IPv4 route"
    standalone_no_route -4 1.1.1.1 || return 1
    stage="check guest public IPv6 route"
    standalone_no_route -6 2606:4700:4700::1111
}

standalone_require_offline() {
    local attempt retries=${1:-30} allow_unplug=${2:-never} unplugged=no deadline=$((SECONDS + 90))
    for ((attempt = 1; attempt <= retries && SECONDS < deadline; ++attempt)); do
        if standalone_offline_attempt; then
            return 0
        elif [[ $? == 2 ]]; then
            return 1
        fi
        if (( attempt < retries && SECONDS < deadline )); then sleep 1; fi
    done
    return 1
}
