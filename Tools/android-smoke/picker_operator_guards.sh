#!/usr/bin/env bash
# Sourced by the picker operator and its offline shell tests.

picker_check_sources() {
    local mode=${1:-checkout} submodules path
    local media=TMessagesProj_Modules/media/build-logic-settings
    if [[ ! -s $media/settings.gradle && ! -s $media/settings.gradle.kts ]] ||
       [[ ! -s $media/build.gradle && ! -s $media/build.gradle.kts ]]; then
        echo "Missing the media settings included build ($media); initialize the checkout recursively first." >&2
        return 2
    fi
    [[ -s Tools/analyzer/analyzer.zip ]] || {
        echo "Missing the checked-in Tools/analyzer/analyzer.zip needed for the local Android build." >&2
        return 2
    }
    # The Docker source snapshot omits root Git metadata. Its caller checked the original
    # recursive checkout already; detect incomplete copies of the actual native trees here too.
    submodules=$(git config --file .gitmodules --get-regexp '^submodule\..*\.path$') || return 2
    while read -r _ path; do
        if [[ ! -d $path || -z $(find "$path" -mindepth 1 -maxdepth 1 ! -name .git -print -quit) ]]; then
            echo "Missing submodule files: $path. An initialized gitlink does not replace source files." >&2
            return 2
        fi
    done <<<"$submodules"
    if [[ $mode == checkout ]]; then
        submodules=$(git submodule status --recursive) || return 2
        if [[ -z $submodules ]] || grep -q '^[+U-]' <<<"$submodules"; then
            echo "One or more recursive submodule checkouts are missing or not at the pinned commits." >&2
            return 2
        fi
    fi
}

# Hosted workflow only: materialize one known upstream update=none gitlink.
# Reject local gitlink changes and populated checkouts at a different commit.
picker_materialize_ci_pin() {
    local parent=$1 child=$2 pinned indexed entry status actual
    pinned=$(git -C "$parent" rev-parse --verify "HEAD:$child") || return 2
    indexed=$(git -C "$parent" rev-parse --verify ":$child") || return 2
    entry=$(git -C "$parent" ls-tree HEAD -- "$child") || return 2
    if [[ $entry != "160000 commit $pinned"$'\t'"$child" || $indexed != "$pinned" ]]; then
        echo "Not an unchanged pinned gitlink: $parent/$child" >&2
        return 2
    fi

    status=$(git -C "$parent" submodule status -- "$child") || return 2
    [[ $status != *$'\n'* ]] || return 2
    case "${status:0:1}" in
        -) git -C "$parent" submodule update --init --depth 1 --checkout -- "$child" || return 2 ;;
        ' ') ;;
        *) echo "Refusing to overwrite a mismatched or unmerged checkout: $parent/$child" >&2; return 2 ;;
    esac

    [[ -e $parent/$child/.git ]] || return 2
    actual=$(git -C "$parent/$child" rev-parse --verify HEAD) || return 2
    if [[ $actual != "$pinned" ]]; then
        echo "Did not materialize pinned checkout: $parent/$child" >&2
        return 2
    fi
}

picker_exec_emulator() {
    local mode=$1
    shift
    if [[ $mode == tcg ]]; then
        ANDROID_I_WANT_MY_TCG=yes exec "$@"
    else
        exec env -u ANDROID_I_WANT_MY_TCG "$@"
    fi
}

# Use only the exact package's single reported primaryAbi, never a fallback.
picker_confirm_arm_target_abi() {
    local found
    found=$(awk -F= '/^[[:space:]]+primaryCpuAbi=/ {print $2}' <<<"$1")
    [[ $found == arm64-v8a ]] || return 1
    printf '%s\n' "$found"
}
