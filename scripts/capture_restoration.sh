#!/usr/bin/env bash
# Run on a dedicated 320 dpi Android emulator with the debug APK installed.
# The debug route selectors exercise rendering. They bypass ordinary navigation.
set -euo pipefail
serial=${1:?Pass an emulator serial and output directory}
out=${2:?Pass an output directory}
[[ "$serial" == emulator-* ]] || { echo "Use an emulator for display changes." >&2; exit 1; }
device() { adb -s "$serial" "$@"; }
density=$(device shell wm density | tail -1 | tr -d '\r' | awk '{print $NF}')
[[ "$density" == 320 ]] || { echo "Expected a 320 dpi emulator." >&2; exit 1; }
previous_density=$(device shell wm density | tr -d '\r' | sed -n 's/^Override density: //p')
previous=$(device shell wm size | tr -d '\r' | sed -n 's/^Override size: //p')
previous_font=$(device shell settings get system font_scale | tr -d '\r')
font_changed=0
restore_display() {
    device shell wm size "${previous:-reset}"
    if [[ "${ALL_ROUTES:-0}" == 1 ]]; then device shell wm density "${previous_density:-reset}"; fi
    if [[ "$font_changed" == 1 ]]; then
        if [[ "$previous_font" == null ]]; then
            device shell settings delete system font_scale >/dev/null
        else
            device shell settings put system font_scale "$previous_font"
        fi
    fi
}
mkdir -p "$out"
capture_pages() {
    local prefix=$1 theme=$2 screen
    shift 2
    for screen in "$@"; do
        echo "$prefix-$screen"
        device shell am start -W -n com.lexicon.debug/com.lexicon.MainActivity \
            --es lexora_theme "$theme" --es lexicon_screen "$screen" >/dev/null
        sleep "${SETTLE_SECONDS:-3}"
        if [[ "$screen" == languages ]]; then
            # The activity can report ready while the previous page is still visible.
            # Do not record the preceding page as Languages.
            local ready=0 dump=/sdcard/lexora-capture-window.xml
            for attempt in 1 2 3; do
                if device shell uiautomator dump "$dump" >/dev/null &&
                    device exec-out cat "$dump" | grep 'text="Language Explorer"' >/dev/null; then
                    ready=1
                    break
                fi
            done
            device shell rm -f "$dump"
            [[ $ready == 1 ]] || { echo "Language Explorer did not appear" >&2; return 1; }
        fi
        device shell pidof com.lexicon.debug >/dev/null
        device shell dumpsys window windows | grep 'mCurrentFocus=.*com.lexicon.debug/com.lexicon.MainActivity' >/dev/null
        device exec-out screencap -p > "$out/$prefix-$screen.png"
    done
}
trap restore_display EXIT
# Capture all standalone debug destinations. Open the sidebar last because
# it overlays the current destination and can obscure subsequent captures.
if [[ "${ALL_ROUTES:-0}" == 1 ]]; then
    # API 28 limits overrides to twice the physical screen dimensions.
    device shell wm density 160
    density=$(device shell wm density | tr -d '\r' | tail -1 | awk '{print $NF}')
    [[ "$density" == 160 ]] || exit 3
    pages=(home dictionary_home word_of_the_day word_detail collections my_notes study_lists
        quick_templates search_discovery search_results expanded_exploration translations
        translation_studio conversation voice_interpreter camera_translator scan_review
        document_translation selected_text draft_editor welcome settings appearance input
        privacy help history shelf list_detail editor flashcards progress plan reading book
        reader languages italian downloads phrases builder more explore profile sidebar)
    for viewport in ${VIEWPORTS:-320x568 360x800 384x854 412x915}; do
        [[ "$viewport" =~ ^[0-9]+x[0-9]+$ ]] || exit 2
        width=${viewport%x*}
        height=${viewport#*x}
        device shell wm size "$viewport"
        sleep 2
        actual=$(device shell wm size | tr -d '\r' | tail -1 | awk '{print $NF}')
        echo "$viewport at $actual pixels, $density dpi"
        [[ "$actual" == "$viewport" ]] || exit 3
        for theme in light dark; do
            capture_pages "$viewport-$theme" "$theme" "${pages[@]}"
            device shell input keyevent BACK
        done
    done
    exit 0
fi
if [[ "${DICTIONARY_ONLY:-0}" == 1 ]]; then
    font_changed=1
    device shell settings put system font_scale 1.0
    for viewport in 360x800 384x854 412x915 320x568; do
        width=${viewport%x*}
        height=${viewport#*x}
        device shell wm size "$((2 * width))x$((2 * height))"
        sleep 1
        for theme in dark light; do
            capture_pages "$width-$theme" "$theme" dictionary_home word_of_the_day
        done
    done
    device shell settings put system font_scale 1.3
    sleep 1
    capture_pages 320-large dark dictionary_home
    device shell input swipe 370 740 370 155 450
    sleep 1
    device exec-out screencap -p > "$out/320-large-bottom-dictionary_home.png"
    capture_pages 320-large dark word_of_the_day
    exit 0
fi
if [[ "${NIGHT_ONLY:-0}" == 1 ]]; then
    font_changed=1
    device shell settings put system font_scale 1.0
    device shell wm size 720x1600
    sleep 2
    capture_pages 360 dark home dictionary_home word_detail word_of_the_day search_discovery \
        search_results translations expanded_exploration collections my_notes editor quick_templates \
        shelf study_lists list_detail flashcards progress plan history reading book reader languages \
        italian downloads phrases builder selected_text translation_studio draft_editor conversation \
        voice_interpreter document_translation scan_review settings appearance privacy help profile \
        input more welcome sidebar
    device shell input keyevent BACK
    for viewport in 384x854 412x915 320x568; do
        width=${viewport%x*}
        height=${viewport#*x}
        device shell wm size "$((2 * width))x$((2 * height))"
        if [[ "$width" == 320 ]]; then
            device shell settings put system font_scale 1.3
            width=320-large
        fi
        sleep 2
        capture_pages "$width" dark dictionary_home word_detail search_results collections \
            study_lists languages settings sidebar
        device shell input keyevent BACK
    done
    exit 0
fi
for viewport in 320x568 384x854 412x915 360x800; do
    width=${viewport%x*}
    height=${viewport#*x}
    device shell wm size "$((2 * width))x$((2 * height))"
    sleep 2
    if [[ "${SETTINGS_ONLY:-0}" == 1 ]]; then
        capture_pages "$width" light sidebar settings
        continue
    fi
    capture_pages "$width" light dictionary_home word_detail study_lists reading settings selected_text translation_studio
done
if [[ "${SETTINGS_ONLY:-0}" == 1 ]]; then
    capture_pages 360 light appearance input privacy help more profile
    capture_pages dark dark sidebar settings appearance privacy
    font_changed=1
    device shell wm size 640x1136
    device shell settings put system font_scale 1.3
    sleep 2
    capture_pages 320-large light sidebar settings appearance privacy
    exit 0
fi
capture_pages 360 light languages appearance collections my_notes quick_templates \
    draft_editor conversation voice_interpreter document_translation \
    search_discovery search_results expanded_exploration translations scan_review \
    book reader italian downloads phrases builder flashcards progress plan shelf editor \
    list_detail history more profile input privacy help welcome explore
capture_pages dark dark dictionary_home word_detail study_lists reading settings languages selected_text translation_studio
if [[ "${CAPTURE_LARGE_TEXT:-0}" == 1 ]]; then
    font_changed=1
    device shell wm size 640x1136
    device shell settings put system font_scale 1.3
    sleep 2
    capture_pages 320-large light selected_text translation_studio draft_editor
fi
