package io.github.kaori050.xplayer

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

class SaturnApplication:Application() {
    override fun onCreate() {
        super.onCreate()
        Language.init(this)
    }
    override fun onConfigurationChanged(newConfig:Configuration) {
        super.onConfigurationChanged(newConfig)
        Language.init(this)
    }
}

internal object Language {
    private lateinit var base:Context
    @Volatile private var localized:Context?=null
    val options=listOf("en" to "English","system" to "System","fr" to "Français","de" to "Deutsch",
        "zh-CN" to "简体中文","es" to "Español","uk" to "Українська","ja" to "日本語","it" to "Italiano","ru" to "Русский")
    fun selected(context:Context)=context.getSharedPreferences("appearance",Context.MODE_PRIVATE).getString("language","en") ?: "en"
    fun wrap(context:Context):Context {
        val tag=selected(context)
        val locale=if(tag=="system") android.content.res.Resources.getSystem().configuration.locales[0] else Locale.forLanguageTag(tag)
        val config=Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
    fun init(context:Context) { base=context.applicationContext; localized=wrap(base) }
    fun set(context:Context,tag:String) {
        context.getSharedPreferences("appearance",Context.MODE_PRIVATE).edit().putString("language",tag).apply()
        init(context)
    }
    fun text(id:Int,vararg args:Any)=if(args.isEmpty()) localized?.getString(id).orEmpty() else localized?.getString(id,*args).orEmpty()
    fun quantity(id:Int,count:Int)=localized?.resources?.getQuantityString(id,count,count) ?: count.toString()
}

internal fun tr(id:Int,vararg args:Any)=Language.text(id,*args)
internal fun localLabel(value:String):String=when(value) {
    "My music" -> tr(R.string.ui_my_music_0).ifBlank { value }
    "Streaming" -> tr(R.string.ui_streaming_1).ifBlank { value }
    "Settings" -> tr(R.string.ui_settings_2).ifBlank { value }
    "Close" -> tr(R.string.ui_close_3).ifBlank { value }
    "System" -> tr(R.string.ui_system_4).ifBlank { value }
    "Light" -> tr(R.string.ui_light_5).ifBlank { value }
    "Dark" -> tr(R.string.ui_dark_6).ifBlank { value }
    "Library" -> tr(R.string.ui_library_8).ifBlank { value }
    "+ Album" -> tr(R.string.ui_album_9).ifBlank { value }
    "Choose folder" -> tr(R.string.ui_choose_folder_10).ifBlank { value }
    "+ Add folder" -> tr(R.string.ui_add_folder_11).ifBlank { value }
    "Refresh" -> tr(R.string.ui_refresh_12).ifBlank { value }
    "Folder" -> tr(R.string.ui_folder_13).ifBlank { value }
    "Tracks" -> tr(R.string.ui_tracks_14).ifBlank { value }
    "Play all" -> tr(R.string.ui_play_all_16).ifBlank { value }
    "New album" -> tr(R.string.ui_new_album_17).ifBlank { value }
    "Name" -> tr(R.string.ui_name_18).ifBlank { value }
    "Create" -> tr(R.string.ui_create_19).ifBlank { value }
    "Cancel" -> tr(R.string.ui_cancel_20).ifBlank { value }
    "No tracks in this folder." -> tr(R.string.ui_no_tracks_in_this_folder_21).ifBlank { value }
    "Choose a music folder. Subfolders are included." -> tr(R.string.ui_choose_a_music_folder_subfolders_are_included_22).ifBlank { value }
    "Album tracks unavailable. Refresh the source folder." -> tr(R.string.ui_album_tracks_unavailable_refresh_the_source_fold_23).ifBlank { value }
    "Cannot play file. Check folder access and format." -> tr(R.string.ui_cannot_play_file_check_folder_access_and_format_26).ifBlank { value }
    "Stream unavailable. Check your network or try another result." -> tr(R.string.ui_stream_unavailable_check_your_network_or_try_ano_27).ifBlank { value }
    "Service unavailable. Tap to retry." -> tr(R.string.ui_service_unavailable_tap_to_retry_28).ifBlank { value }
    "Cannot read library" -> tr(R.string.ui_cannot_read_library_29).ifBlank { value }
    "Cannot open folder. Select it again." -> tr(R.string.ui_cannot_open_folder_select_it_again_30).ifBlank { value }
    "Cannot save selection" -> tr(R.string.ui_cannot_save_selection_31).ifBlank { value }
    "Cannot save album" -> tr(R.string.ui_cannot_save_album_32).ifBlank { value }
    "Cannot update playlist" -> tr(R.string.ui_cannot_update_playlist_33).ifBlank { value }
    "Favorites" -> tr(R.string.ui_favorites_34).ifBlank { value }
    "Menu" -> tr(R.string.ui_menu_35).ifBlank { value }
    "Minimize" -> tr(R.string.ui_minimize_36).ifBlank { value }
    "Play" -> tr(R.string.ui_play_37).ifBlank { value }
    "Pause" -> tr(R.string.ui_pause_38).ifBlank { value }
    "Previous" -> tr(R.string.ui_previous_39).ifBlank { value }
    "Next" -> tr(R.string.ui_next_40).ifBlank { value }
    "Shuffle" -> tr(R.string.ui_shuffle_41).ifBlank { value }
    "Queue" -> tr(R.string.ui_queue_42).ifBlank { value }
    "Clear queue?" -> tr(R.string.ui_clear_queue_43).ifBlank { value }
    "Clear" -> tr(R.string.ui_clear_44).ifBlank { value }
    "Save" -> tr(R.string.ui_save_45).ifBlank { value }
    "Remove" -> tr(R.string.ui_remove_46).ifBlank { value }
    "Equalizer" -> tr(R.string.ui_equalizer_47).ifBlank { value }
    "Add to favorites" -> tr(R.string.ui_add_to_favorites_48).ifBlank { value }
    "Remove from favorites" -> tr(R.string.ui_remove_from_favorites_49).ifBlank { value }
    "Add to playlist" -> tr(R.string.ui_add_to_playlist_50).ifBlank { value }
    "off" -> tr(R.string.ui_off_52).ifBlank { value }
    "one" -> tr(R.string.ui_one_53).ifBlank { value }
    "all" -> tr(R.string.ui_all_54).ifBlank { value }
    "Track info" -> tr(R.string.ui_track_info_55).ifBlank { value }
    "Go to artist" -> tr(R.string.ui_go_to_artist_56).ifBlank { value }
    "Share" -> tr(R.string.ui_share_57).ifBlank { value }
    "Sleep timer" -> tr(R.string.ui_sleep_timer_58).ifBlank { value }
    "Turn off" -> tr(R.string.ui_turn_off_59).ifBlank { value }
    "Local file" -> tr(R.string.ui_local_file_60).ifBlank { value }
    "Search in " -> tr(R.string.ui_search_in_61).ifBlank { value }
    "New collection" -> tr(R.string.ui_new_collection_62).ifBlank { value }
    "Save queue" -> tr(R.string.ui_save_queue_63).ifBlank { value }
    "Cannot open menu" -> tr(R.string.ui_cannot_open_menu_64).ifBlank { value }
    "Search" -> tr(R.string.ui_search_65).ifBlank { value }
    "All" -> tr(R.string.ui_all_67).ifBlank { value }
    "+ New playlist" -> tr(R.string.ui_new_playlist_68).ifBlank { value }
    "+ Playlist" -> tr(R.string.ui_playlist_69).ifBlank { value }
    "Playlists" -> tr(R.string.ui_playlists_70).ifBlank { value }
    "New playlist" -> tr(R.string.ui_new_playlist_71).ifBlank { value }
    "Edit playlists" -> tr(R.string.ui_edit_playlists_72).ifBlank { value }
    "Done" -> tr(R.string.ui_done_73).ifBlank { value }
    "Track or artist" -> tr(R.string.ui_track_or_artist_74).ifBlank { value }
    "Enter a title and tap Search" -> tr(R.string.ui_enter_a_title_and_tap_search_75).ifBlank { value }
    "More results" -> tr(R.string.ui_more_results_77).ifBlank { value }
    "No tracks found" -> tr(R.string.ui_no_tracks_found_78).ifBlank { value }
    "Cannot open collections. Retry" -> tr(R.string.ui_cannot_open_collections_retry_79).ifBlank { value }
    "Cannot save changes" -> tr(R.string.ui_cannot_save_changes_80).ifBlank { value }
    "No response from " -> tr(R.string.ui_no_response_from_81).ifBlank { value }
    "Close equalizer" -> tr(R.string.ui_close_equalizer_82).ifBlank { value }
    "Custom" -> tr(R.string.ui_custom_83).ifBlank { value }
    "Reset" -> tr(R.string.ui_reset_85).ifBlank { value }
    "Import" -> tr(R.string.ui_import_86).ifBlank { value }
    "Export" -> tr(R.string.ui_export_87).ifBlank { value }
    "Export complete" -> tr(R.string.ui_export_complete_88).ifBlank { value }
    "Cannot write file" -> tr(R.string.ui_cannot_write_file_89).ifBlank { value }
    "Invalid preset file" -> tr(R.string.ui_invalid_preset_file_90).ifBlank { value }
    "Rename" -> tr(R.string.ui_rename_91).ifBlank { value }
    "Duplicate" -> tr(R.string.ui_duplicate_92).ifBlank { value }
    "Delete" -> tr(R.string.ui_delete_93).ifBlank { value }
    "Preset name" -> tr(R.string.ui_preset_name_94).ifBlank { value }
    "Advanced settings +" -> tr(R.string.ui_advanced_settings_95).ifBlank { value }
    "Profiles by device type" -> tr(R.string.ui_profiles_by_device_type_97).ifBlank { value }
    "Preamp, dB" -> tr(R.string.ui_preamp_db_98).ifBlank { value }
    "Bass, dB" -> tr(R.string.ui_bass_db_99).ifBlank { value }
    "Mono" -> tr(R.string.ui_mono_100).ifBlank { value }
    "Stereo width" -> tr(R.string.ui_stereo_width_101).ifBlank { value }
    "Balance L / R" -> tr(R.string.ui_balance_l_r_102).ifBlank { value }
    "Balance and width require stereo" -> tr(R.string.ui_balance_and_width_require_stereo_103).ifBlank { value }
    "Loudness" -> tr(R.string.ui_loudness_104).ifBlank { value }
    "Automatic headroom" -> tr(R.string.ui_automatic_headroom_105).ifBlank { value }
    "Peak limiter is always active during processing." -> tr(R.string.ui_peak_limiter_is_always_active_during_processing_106).ifBlank { value }
    "Gain, dB" -> tr(R.string.ui_gain_db_107).ifBlank { value }
    "Reset band" -> tr(R.string.ui_reset_band_108).ifBlank { value }
    "unavailable" -> tr(R.string.ui_unavailable_109).ifBlank { value }
    "Динамик" -> tr(R.string.ui_speaker_110).ifBlank { value }
    "Speaker" -> tr(R.string.ui_speaker_110).ifBlank { value }
    "Наушники" -> tr(R.string.ui_headphones_111).ifBlank { value }
    "Headphones" -> tr(R.string.ui_headphones_111).ifBlank { value }
    "Общий" -> tr(R.string.ui_general_112).ifBlank { value }
    "General" -> tr(R.string.ui_general_112).ifBlank { value }
    "Appearance" -> tr(R.string.ui_appearance_113).ifBlank { value }
    "Albums" -> tr(R.string.ui_albums_114).ifBlank { value }
    "Artists" -> tr(R.string.ui_artists_115).ifBlank { value }
    "Genres" -> tr(R.string.ui_genres_116).ifBlank { value }
    "Folders" -> tr(R.string.ui_folders_117).ifBlank { value }
    "Recently added" -> tr(R.string.ui_recently_added_118).ifBlank { value }
    "Title" -> tr(R.string.ui_title_119).ifBlank { value }
    "Artist" -> tr(R.string.ui_artist_120).ifBlank { value }
    "Album" -> tr(R.string.ui_album_121).ifBlank { value }
    "Year" -> tr(R.string.ui_year_122).ifBlank { value }
    "Duration" -> tr(R.string.ui_duration_123).ifBlank { value }
    "Date added" -> tr(R.string.ui_date_added_124).ifBlank { value }
    "Track number" -> tr(R.string.ui_track_number_125).ifBlank { value }
    "Unknown album" -> tr(R.string.ui_unknown_album_126).ifBlank { value }
    "Unknown artist" -> tr(R.string.ui_unknown_artist_127).ifBlank { value }
    "Unknown genre" -> tr(R.string.ui_unknown_genre_128).ifBlank { value }
    "Search library" -> tr(R.string.ui_search_library_129).ifBlank { value }
    "List" -> tr(R.string.ui_list_130).ifBlank { value }
    "Grid" -> tr(R.string.ui_grid_131).ifBlank { value }
    "Sort" -> tr(R.string.ui_sort_132).ifBlank { value }
    "No tracks" -> tr(R.string.ui_no_tracks_135).ifBlank { value }
    "Audio devices" -> tr(R.string.ui_audio_devices_136).ifBlank { value }
    "Streaming quality" -> tr(R.string.ui_streaming_quality_137).ifBlank { value }
    "Data Saver" -> tr(R.string.ui_data_saver_138).ifBlank { value }
    "Balanced" -> tr(R.string.ui_balanced_139).ifBlank { value }
    "High Quality" -> tr(R.string.ui_high_quality_140).ifBlank { value }
    "Automatic" -> tr(R.string.ui_automatic_141).ifBlank { value }
    "Streaming services" -> tr(R.string.ui_streaming_services_142).ifBlank { value }
    "About" -> tr(R.string.ui_about_143).ifBlank { value }
    "Source code" -> tr(R.string.ui_source_code_144).ifBlank { value }
    "Documentation" -> tr(R.string.ui_documentation_145).ifBlank { value }
    "Open-source licenses" -> tr(R.string.ui_open_source_licenses_146).ifBlank { value }
    "Changelog" -> tr(R.string.ui_changelog_147).ifBlank { value }
    "Developer" -> tr(R.string.ui_developer_148).ifBlank { value }
    "Feedback" -> tr(R.string.ui_feedback_149).ifBlank { value }
    "Report a bug / Request a feature" -> tr(R.string.ui_report_a_bug_request_a_feature_150).ifBlank { value }
    "Library statistics" -> tr(R.string.ui_library_statistics_151).ifBlank { value }
    "Total duration" -> tr(R.string.ui_total_duration_152).ifBlank { value }
    "Total size" -> tr(R.string.ui_total_size_153).ifBlank { value }
    "A lightweight music player for Android." -> tr(R.string.ui_a_lightweight_music_player_for_android_154).ifBlank { value }
    "Language" -> tr(R.string.ui_language_155).ifBlank { value }
    "Connect" -> tr(R.string.ui_connect_156).ifBlank { value }
    "Check connection" -> tr(R.string.ui_check_connection_157).ifBlank { value }
    "Disconnect" -> tr(R.string.ui_disconnect_158).ifBlank { value }
    "Not connected" -> tr(R.string.ui_not_connected_159).ifBlank { value }
    "Connected" -> tr(R.string.ui_connected_160).ifBlank { value }
    "Connected (saved)" -> tr(R.string.ui_connected_saved_161).ifBlank { value }
    "Reconnect required" -> tr(R.string.ui_reconnect_required_162).ifBlank { value }
    "Service unavailable" -> tr(R.string.ui_service_unavailable_164).ifBlank { value }
    "Connection unavailable" -> tr(R.string.ui_connection_unavailable_165).ifBlank { value }
    "Authorization failed" -> tr(R.string.ui_authorization_failed_166).ifBlank { value }
    "Account connected" -> tr(R.string.ui_account_connected_167).ifBlank { value }
    "Manage Spotify access" -> tr(R.string.ui_manage_spotify_access_168).ifBlank { value }
    "Unable to disconnect" -> tr(R.string.ui_unable_to_disconnect_169).ifBlank { value }
    "Complete authorization in your browser, then check connection." -> tr(R.string.ui_complete_authorization_in_your_browser_then_chec_170).ifBlank { value }
    "Register your own API application and add this exact redirect URI:" -> tr(R.string.ui_register_your_own_api_application_and_add_this_e_171).ifBlank { value }
    "Account access only. Spotify full-track playback is not supported." -> tr(R.string.ui_account_access_only_spotify_full_track_playback__172).ifBlank { value }
    "Use only credentials issued to you. Account access is separate from the existing streaming search." -> tr(R.string.ui_use_only_credentials_issued_to_you_account_acces_173).ifBlank { value }
    else -> value
}
