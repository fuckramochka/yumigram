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

picker_exec_emulator() {
    local mode=$1
    shift
    if [[ $mode == tcg ]]; then
        ANDROID_I_WANT_MY_TCG=yes exec "$@"
    else
        exec env -u ANDROID_I_WANT_MY_TCG "$@"
    fi
}
