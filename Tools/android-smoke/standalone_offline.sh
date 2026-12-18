# Sourced by the disposable Standalone runner. device() must remain pinned.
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

    stage="verify guest IPv4 and IPv6 default route tables"
    ipv4=$(device shell ip -4 route show table all 2>/dev/null) &&
        ipv6=$(device shell ip -6 route show table all 2>/dev/null) &&
        ! grep -Eq '^[[:space:]]*((unicast )?default)([[:space:]]|$)' <<<"$ipv4"$'\n'"$ipv6" || return 1
    stage="check guest emulator-host alias route"
    standalone_no_route -4 10.0.2.2 || return 1
    stage="check guest public IPv4 route"
    standalone_no_route -4 1.1.1.1 || return 1
    stage="check guest public IPv6 route"
    standalone_no_route -6 2606:4700:4700::1111
}

standalone_require_offline() {
    local attempt retries=${1:-30} deadline=$((SECONDS + 90))
    for ((attempt = 1; attempt <= retries && SECONDS < deadline; ++attempt)); do
        if standalone_offline_attempt; then return 0; fi
        if (( attempt < retries && SECONDS < deadline )); then sleep 1; fi
    done
    return 1
}
