#!/usr/bin/env bash
# The single local/Actions entry point for the offline Yumigram QA matrix.
set -euo pipefail
: "${HOST_JUNIT_CLASSPATH:?Set HOST_JUNIT_CLASSPATH to JUnit, Hamcrest and org.json JARs (see Tools/QA-HOST.md)}"
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
java -version
bash Tools/player-tests/run.sh
python3 Tools/player-tests/check_full_player_buffer.py
python3 Tools/player-tests/check_full_player_accessibility.py
bash Tools/player-tests/run-library.sh
bash Tools/player-tests/run-private-cache.sh
sh Tools/profile-tests/run.sh
bash Tools/profile-tests/remember-profile-tab.sh
bash Tools/profile-tests/profile-tab-disk-store.sh
bash Tools/profile-tests/profile-tab-persistence.sh
python3 Tools/profile-tests/check_profile_toggle.py
python3 Tools/profile-tests/check_profile_audio_lifecycle.py
python3 Tools/profile-tests/check_profile_deep_link.py
python3 Tools/standard-tests/check_swipe_rebuild.py
python3 Tools/standard-tests/check_compose_fab_rebuild.py
python3 Tools/standard-tests/check_folder_recreation.py
python3 Tools/standard-tests/check_pinned_return.py
python3 Tools/chat-tests/check_link_preview_dismissal.py
bash Tools/standard-tests/run_studio_swipe.sh
python3 Tools/standard-tests/check_studio_page_scroll.py
bash Tools/standard-tests/run_compact_sticker.sh
sh Tools/artwork-tests/run.sh
python3 Tools/check_badge_tap.py
python3 Tools/check_badge_row_visibility.py
python3 Tools/check_badge_accessibility_route.py
python3 Tools/check_badge_contrast.py
python3 Tools/check_badge_motion.py
python3 Tools/check_badge_preview.py
python3 Tools/check_queue_gestures.py
python3 Tools/check_host_modules.py
python3 Tools/check_resource_text.py
python3 Tools/check_interface_settings_hierarchy.py
python3 Tools/check_interface_settings_search.py
python3 Tools/check_interface_settings_history.py
python3 Tools/check_yumi_client_entry.py
python3 Tools/standard-tests/check_yumior_tide_contract.py .
python3 Tools/standard-tests/check_yumior_foundation.py .
python3 Tools/standard-tests/check_yumior_controls.py .
python3 Tools/standard-tests/check_yumior_navigation_rows.py .
python3 Tools/standard-tests/check_yumior_icon_grammar.py .
python3 Tools/standard-tests/check_yumior_captions.py .
python3 Tools/standard-tests/check_yumior_plain_switch.py .
python3 Tools/standard-tests/check_yumior_tide_routes.py .
python3 Tools/standard-tests/check_yumior_subpages.py .
python3 Tools/standard-tests/check_yumior_selector.py .
python3 Tools/standard-tests/check_yumior_header.py .
python3 Tools/standard-tests/check_yumior_dashboard_layout.py .
bash Tools/standard-tests/run_yumior_depth_orbit.sh
python3 Tools/standard-tests/check_yumior_depth_stage.py
python3 Tools/standard-tests/check_yumior_depth_orbit_session.py .
python3 Tools/standard-tests/check_yumior_detail_accessibility.py .
python3 Tools/standard-tests/check_yumior_native_dialogs.py .
python3 Tools/standard-tests/check_yumior_forms.py .
python3 Tools/standard-tests/check_yumior_truthful_transfer.py .
python3 Tools/player-tests/check_yumior_music_t10.py
python3 Tools/standard-tests/check_yumior_dialogs.py .
python3 Tools/check_dashboard_seek_actions.py .
python3 Tools/standard-tests/check_yumior_deep_seam.py .
python3 Tools/standard-tests/check_yumior_plum_undertone.py .
python3 Tools/standard-tests/check_yumior_choice_group.py .
python3 Tools/standard-tests/check_yumior_group_routes.py .
python3 Tools/standard-tests/check_yumior_visual_polish.py .
python3 Tools/standard-tests/check_yumior_subpage_compaction.py .
python3 Tools/standard-tests/check_yumior_status_reserve.py
python3 Tools/standard-tests/check_process_exit_history.py
# T22 opt-in native report: synthetic metadata only.
python3 Tools/standard-tests/check_yumi_native_tombstone_summary.py
python3 Tools/standard-tests/check_yumi_native_crash_report.py
python3 Tools/standard-tests/check_native_crash_report_locales.py
python3 Tools/standard-tests/check_native_crash_report_integration.py
python3 Tools/standard-tests/check_yumi_native_crash_ui.py
# Background message delivery regression gates.
python3 Tools/check_notification_service_restart.py
python3 Tools/standard-tests/check_yumi_global_background_settings.py
python3 Tools/standard-tests/check_push_delivery_completion.py
python3 Tools/standard-tests/check_push_user_id.py
python3 Tools/standard-tests/check_fcm_deleted_messages_recovery.py
python3 Tools/standard-tests/check_keep_alive_admission.py
# T21 native graphics ownership and memory-pressure checks.
python3 Tools/profile-tests/check_profile_gallery_blur_ownership.py
python3 Tools/standard-tests/check_profile_gift_shader_lifecycle.py
python3 Tools/standard-tests/check_preview_close_references.py .
python3 Tools/standard-tests/check_wallpaper_memory_trim.py
python3 Tools/standard-tests/check_yumior_registry_routes.py .
python3 Tools/check_dashboard_quiet_visual.py
python3 Tools/check_dashboard_hub_clarity.py
python3 Tools/check_yumior_release_snapshot.py
python3 Tools/check_yumi_search_dispatch.py
python3 Tools/check_yumior_search_rebuild.py
python3 Tools/standard-tests/check_yumior_sleep_timer_tick.py
python3 Tools/standard-tests/check_yumior_appearance_state.py
python3 Tools/standard-tests/check_yumior_ai_modal_owner.py
python3 Tools/standard-tests/check_yumior_update_cancel_ownership.py
python3 Tools/standard-tests/check_yumior_update_worker_admission.py
python3 Tools/check_dashboard_outline_contrast.py
python3 Tools/check_yumior_home_release_version.py
python3 Tools/standard-tests/check_yumior_disabled_labels.py
python3 Tools/standard-tests/check_yumior_ai_model_operation.py
python3 Tools/standard-tests/check_yumior_hub_forms.py
python3 Tools/standard-tests/check_yumior_update_async.py
# T15 native action identity, visual form states, shared transfer track, and modal ownership.
python3 Tools/standard-tests/check_yumior_action_epoch.py
python3 Tools/standard-tests/check_yumior_progress_track.py
python3 Tools/standard-tests/check_yumior_form_action_states.py
python3 Tools/standard-tests/check_yumior_diagnostics_dialog_owner.py
python3 Tools/player-tests/check_yumior_player_dialog_owner.py
python3 Tools/check_yumior_backup_lifecycle.py
# T16 shared wheel controls, shortcut ownership, favorites playback and cached status.
python3 Tools/standard-tests/check_yumior_wheel_controls.py
python3 Tools/check_yumior_shortcut_owner.py
python3 Tools/player-tests/check_yumior_favorites_playback_owner.py
python3 Tools/standard-tests/check_yumior_cache_and_exit_admission.py
# T17 native dashboard and dialog action ownership, developer UI and removal access.
python3 Tools/check_dashboard_now_playing_action.py
python3 Tools/check_yumior_hub_modal_owner.py
python3 Tools/player-tests/check_yumior_favorites_removal_accessibility.py
python3 Tools/standard-tests/check_yumior_developer_operation.py
# T18 measured section and actual locale layout; nonempty keyboard matching.
python3 Tools/check_dashboard_physical_rtl.py
python3 Tools/check_yumior_search_empty_transliteration.py
python3 Tools/player-tests/check_yumior_music_control_skin.py
python3 Tools/standard-tests/check_yumior_gray_section.py
# T19 real search grouping and AI pressed/focus contrast.
python3 Tools/check_yumior_search_sections.py
python3 Tools/standard-tests/check_yumior_ai_hero_feedback.py
python3 Tools/player-tests/check_yumior_eq_preset_choices.py
python3 Tools/android-smoke/check_yumior_device_suite.py
python3 Tools/check_dashboard_feedback.py .
python3 Tools/check_dashboard_motion.py
# Retired custom privacy features: synthetic native semantics and old-settings
# migration, no app data, media or live requests.
python3 Tools/check_removed_privacy_native.py
python3 Tools/check_removed_privacy_storage.py
python3 Tools/check_removed_privacy_settings.py
# O1: source-extracted native lifecycle and measured hot-path regressions.
python3 Tools/check_media_observer_lifecycle.py
python3 Tools/standard-tests/check_gallery_count.py
python3 Tools/check_ai_conversation_refresh.py
python3 Tools/check_profile_v2_gift_frame_allocations.py
python3 Tools/check_recycler_section_neighbours.py
python3 Tools/profile-tests/check_dialogs_empty_scroll_scope.py
# O2: exact gallery order, AI bounded search and UI frame/poll lifecycle.
python3 Tools/check_profile_v2_gift_light_arc.py
python3 Tools/standard-tests/check_gallery_album_order.py
python3 Tools/check_ai_bounded_search.py
python3 Tools/check_fastscroll_date_timing.py
python3 Tools/check_dashboard_poll_lifecycle.py
# O3: compact comment draw allocations, native delayed callback, unread ID membership.
python3 Tools/check_compact_comment_render.py
python3 Tools/check_previous_press_guard.py
python3 Tools/check_unread_counter_ids.py
# O4: drawable cache, deferred audio ownership, cache compaction and picker checkmarks.
python3 Tools/check_media_action_tint.py
python3 Tools/check_rewind_prestart_lifecycle.py
python3 Tools/check_user_cache_compaction.py
python3 Tools/standard-tests/check_picker_list_selection.py
# O5: recycled story checkmarks and elapsed-time native date fade.
python3 Tools/standard-tests/check_story_checkbox_lifecycle.py
python3 Tools/check_fastscroll_date_fade.py
# O6: delayed native decoder ownership and null-label reappearance.
python3 Tools/check_delayed_speed_resume_owner.py
python3 Tools/check_fastscroll_label_lifecycle.py
# O7: native membership lookup, sort-local metadata, thumbnail ownership and grid pass sizing.
python3 Tools/check_dialog_premium_membership.py
python3 Tools/standard-tests/check_document_sort_metadata.py
python3 Tools/standard-tests/check_story_thumbnail_generation.py
python3 Tools/check_flow_grid_pass_cache.py
# O8: local query generation, conservative thumbnail reuse, canceled tap and terminal pending ownership.
python3 Tools/standard-tests/check_document_local_search_generation.py
python3 Tools/standard-tests/check_story_thumbnail_decode.py
python3 Tools/check_fastscroll_cancel_tap.py
python3 Tools/check_reload_pending_lifecycle.py
# O9: terminal request/receiver, stale worker and avatar camera ownership.
python3 Tools/check_pinned_pending_lifecycle.py
python3 Tools/standard-tests/check_document_storage_refresh_lifecycle.py
python3 Tools/standard-tests/check_story_thumbnail_stale_work.py
python3 Tools/standard-tests/check_avatar_camera_lifecycle.py
# O10: animated text pending owner, picker cap extension, unread pending request.
python3 Tools/check_animated_text_pending.py
python3 Tools/check_unread_pending_lifecycle.py
# O11: settled waveform geometry, null album, reset queue and warm local cache.
python3 Tools/standard-tests/check_waveform_settled_path.py .
python3 Tools/standard-tests/check_picker_null_album_list_mode.py
python3 Tools/check_animated_text_reset.py
python3 Tools/check_localmarks_warm_cache.py
# O12: storyboard handle, native picker token, cache generation and waveform timer.
python3 Tools/standard-tests/check_storyboard_file_close.py .
python3 Tools/standard-tests/check_picker_search_result_token.py .
python3 Tools/check_wallpaper_thumb_cache_generation.py
python3 Tools/standard-tests/check_waveform_clear_timer.py .
# O13: face holder ownership, closed preview admission and local compression handle.
python3 Tools/check_photo_face_bitmap_holder_lifecycle.py
python3 Tools/standard-tests/check_preview_close_epoch.py .
python3 Tools/standard-tests/check_story_compress_streams.py .
# O14: text direction, menu ownership, picker footer notifications and bounded paint slice inflate.
python3 Tools/check_animated_text_direction.py .
python3 Tools/check_instant_menu_listener_lifecycle.py .
python3 Tools/standard-tests/check_picker_search_footer.py .
python3 Tools/standard-tests/check_paint_slice_inflater.py .
# O15: exact reviewed host lifecycle regression fixtures.
python3 Tools/standard-tests/check_range_selector_cancel.py .
python3 Tools/standard-tests/check_range_selector_selectable.py . .
python3 Tools/check_grouped_topic_buffer_lifecycle.py .
python3 Tools/standard-tests/check_image_pipeline_handles.py .
# O16: exact reviewed host lifecycle regression fixtures.
python3 Tools/standard-tests/check_range_selector_cadence.py .
python3 Tools/check_archive_raster_stream_lifecycle.py .
python3 Tools/standard-tests/check_image_cache_streams.py .
# O17: exact reviewed host lifecycle regression fixtures.
python3 Tools/standard-tests/check_animatable_adapter_end.py .
python3 Tools/check_country_search_debounce.py .
python3 Tools/standard-tests/check_timeline_cancelled_bitmaps.py .
# O18: exact reviewed host lifecycle regression fixtures.
python3 Tools/standard-tests/check_recycler_enter_completion.py .
python3 Tools/check_saved_top_message_buffers.py .
python3 Tools/standard-tests/check_picker_shared_panel_animation.py .
python3 Tools/standard-tests/check_preview_bitmap_lifetime.py .
# O19: exact reviewed host lifecycle regression fixtures.
python3 Tools/standard-tests/check_story_timeline_rejected_bitmap.py .
python3 Tools/profile-tests/check_removed_ghost_runtime.py
python3 Tools/profile-tests/check_retired_privacy_ui_routes.py
python3 Tools/check_settings_backup_preview.py
bash Tools/svg-tests/run.sh
bash Tools/updater-tests/run.sh
PYTHONDONTWRITEBYTECODE=1 python3 Tools/test_yumpatch.py
python3 Tools/check_yumi_localization.py
python3 Tools/standard-tests/check_yumi_cloud_language.py
sh Tools/glass-tests/run.sh
python3 Tools/spaces-tests/run.py
python3 Tools/standard-tests/check_standard_consumers.py
# Parser/guard fixtures only. CI never starts ADB or requires a downloaded APK.
PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_capture.py
PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_collect_renders.py
PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_standalone_artifact.py
PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_picker_native_runtime.py
PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_picker_pair_abis.py
PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_picker_pair_manifests.py
bash Tools/android-smoke/test_picker_operator_guards.sh
bash Tools/android-smoke/test_private_adb.sh
bash Tools/android-smoke/test_standalone_offline.sh
PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_offline_preflight.py
python3 Tools/check_apk_badge_localization.py --self-test
bash Tools/run_host_junit.sh
