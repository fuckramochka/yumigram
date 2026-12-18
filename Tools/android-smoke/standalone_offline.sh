# Shared by the disposable Standalone and picker runners. Call only after each
# runner has verified its fresh AVD's unique console identity. device() is pinned.
qa_guest_has_default_route() {
    grep -Eq '^[[:space:]]*((unicast )?default)([[:space:]]|$)' <<<"$1"
}

# Only fixed categories and counts are emitted. Never include IPs, route
# table IDs, unknown interface names, command output or guest identifiers.
qa_guest_route_summary() {
    awk '
        $1 == "default" || ($1 == "unicast" && $2 == "default") {
            count++
            found = 0
            for (i = 2; i < NF; i++) if ($i == "dev") {
                found = 1
                name = $(i + 1)
                if (name == "eth0") eth0 = 1
                else if (name == "dummy0") dummy = 1
                else if (name ~ /^(eth[1-9][0-9]*|en[[:alnum:]_]+)$/) ethernet = 1
                else if (name ~ /^wlan[0-9]+$/) wifi = 1
                else if (name ~ /^(rmnet|radio)[[:alnum:]_]*$/) cellular = 1
                else other = 1
            }
            if (!found) other = 1
        }
        END {
            printf "%d", count
            if (eth0) printf "/eth0"
            if (dummy) printf "/netd-dummy-name"
            if (ethernet) printf "/other-ethernet"
            if (wifi) printf "/wifi"
            if (cellular) printf "/cellular"
            if (other) printf "/other"
        }
    ' <<<"$1"
}

qa_guest_check_debug_privilege() {
    local value
    # Keep ADB itself unprivileged on the emulator's separate host loopback.
    stage="verify disposable API 30 debug guest and unprivileged ADB"
    value=$(device shell id -u 2>/dev/null) && [[ "${value//$'\r'/}" == 2000 ]] || return 1
    value=$(device shell getprop ro.kernel.qemu 2>/dev/null) || return 1
    if [[ "${value//$'\r'/}" != 1 ]]; then
        value=$(device shell getprop ro.boot.qemu 2>/dev/null) && [[ "${value//$'\r'/}" == 1 ]] || return 1
    fi
    value=$(device shell getprop ro.build.version.sdk 2>/dev/null) && [[ "${value//$'\r'/}" == 30 ]] || return 1
    value=$(device shell getprop ro.product.cpu.abi 2>/dev/null) && [[ "${value//$'\r'/}" == x86_64 ]] || return 1
    value=$(device shell getprop ro.build.type 2>/dev/null) && [[ "${value//$'\r'/}" == userdebug ]] || return 1
    value=$(device shell getprop ro.debuggable 2>/dev/null) && [[ "${value//$'\r'/}" == 1 ]] || return 1

    # The pinned Google APIs r16 image has shell-owned group permission for su.
    # Keep ADB itself unprivileged: elevate only individually scoped commands.
    stage="check per-command debug guest privilege"
    value=$(device shell /system/xbin/su 0 /system/bin/id -u 2>/dev/null) &&
        [[ "${value//$'\r'/}" == 0 ]]
}

qa_guest_unplug_emulated_ethernet() {
    local value
    qa_guest_check_debug_privilege || return 1
    stage="unplug disposable virtual Ethernet"
    device shell /system/xbin/su 0 /system/bin/ip link set dev eth0 down >/dev/null 2>&1 || return 1
    stage="confirm guest ADB remains unprivileged"
    value=$(device shell id -u 2>/dev/null) && [[ "${value//$'\r'/}" == 2000 ]]
}

# The API 30 netd sentinel is recognized only if each address family has
# exactly one default, via dummy0 with no gateway/multipath, in the same
# dedicated table. A second default or any unexpected attribute fails closed.
qa_guest_dummy_route_table() {
    awk '
        $1 == "default" || ($1 == "unicast" && $2 == "default") {
            n++
            at = $1 == "unicast" ? 3 : 2
            dev = table = ""
            for (i = at; i < NF; i += 2) {
                if ($i == "dev" && dev == "") dev = $(i+1)
                else if ($i == "table" && table == "") table = $(i+1)
                else if ($i == "scope" && $(i+1) == "link") {}
                else if ($i == "proto" && $(i+1) ~ /^(static|boot)$/) {}
                else if ($i == "metric" && $(i+1) ~ /^[0-9]+$/) {}
                else if ($i == "pref" && $(i+1) == "medium") {}
                else bad = 1
            }
            if (i != NF + 1 || dev != "dummy0" ||
                (table != "dummy0" && table !~ /^[1-9][0-9][0-9][0-9]+$/)) bad = 1
        }
        END { if (n == 1 && !bad) print table; else exit 1 }
    ' <<<"$1"
}

qa_guest_quiesce_netd_dummy() {
    local value table="$1" index
    qa_guest_check_debug_privilege || return 1
    stage="read API 30 netd sentinel kernel interface (scoped su)"
    # Detailed rtnetlink metadata can be restricted to privileged callers.
    # Use the same verified guest privilege as Ethernet changes, read only.
    value=$(device shell /system/xbin/su 0 /system/bin/ip -d link show dev dummy0 2>/dev/null) || return 1
    value=${value//$'\r'/}
    stage="unrecognized API 30 netd sentinel kernel interface evidence"
    # Require one exact device header and a real indented link-kind detail.
    # Reject peer forms (dummy0@ifN), multiple devices, and alternate kinds.
    index=$(awk '
        /^[0-9]+:/ {
            headers++
            if ($1 ~ /^[1-9][0-9]*:$/ && length($1) <= 7 && $2 == "dummy0:" && $3 ~ /^</) {
                link_index = $1
                sub(/:$/, "", link_index)
            }
        }
        /^[[:blank:]]+dummy([[:blank:]]|$)/ { kind++ }
        /^[[:blank:]]+(veth|bridge|tun|tap|macvlan|ipvlan)([[:blank:]]|$)/ { bad = 1 }
        END { if (headers == 1 && link_index != "" && kind == 1 && !bad) print link_index; else exit 1 }
    ' <<<"$value") || return 1
    stage="API 30 netd sentinel route table and kernel ifindex mismatch"
    # netd per-interface route table = kernel ifindex + 1000. iproute2 may
    # format that same table as dummy0 using the guest's rt_tables alias.
    [[ $table == dummy0 || $table == "$((index + 1000))" ]] || return 1
    stage="quiesce disposable netd dummy link"
    # Never delete routes or use ADB root. If down does not remove both
    # defaults, the unchanged all-tables and route-get gates still reject.
    device shell /system/xbin/su 0 /system/bin/ip link set dev dummy0 down >/dev/null 2>&1 || return 1
    stage="confirm guest ADB remains unprivileged"
    value=$(device shell id -u 2>/dev/null) && [[ "${value//$'\r'/}" == 2000 ]]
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
    isolation_detail=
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
    local table4 table6
    ipv4=${ipv4//$'\r'/}; ipv6=${ipv6//$'\r'/}
    local tables="$ipv4"$'\n'"$ipv6"
    if qa_guest_has_default_route "$tables"; then
        stage="default route remains in the disposable guest"
        isolation_detail="IPv4=$(qa_guest_route_summary "$ipv4"); IPv6=$(qa_guest_route_summary "$ipv6"); eth0-down=$unplugged; dummy-down=$dummy_down"
        if [[ $allow_unplug == qemu-api30-eth0 && $unplugged == no ]] &&
           grep -Eq '^[[:space:]]*((unicast )?default)([[:space:]]+[^[:space:]]+)*[[:space:]]+dev[[:space:]]+eth0([[:space:]]|$)' <<<"$tables"; then
            qa_guest_unplug_emulated_ethernet || return 2
            unplugged=yes
            stage="waiting for the guest Ethernet route to disappear"
        elif [[ $allow_unplug == qemu-api30-eth0 && $unplugged == yes && $dummy_down == no ]] &&
            table4=$(qa_guest_dummy_route_table "$ipv4") &&
            table6=$(qa_guest_dummy_route_table "$ipv6") && [[ $table4 == "$table6" ]]; then
            qa_guest_quiesce_netd_dummy "$table4" || return 2
            dummy_down=yes
            stage="waiting for verified dummy defaults to disappear"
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
    local attempt retries=${1:-30} allow_unplug=${2:-never} unplugged=no dummy_down=no deadline=$((SECONDS + 90))
    isolation_detail=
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
