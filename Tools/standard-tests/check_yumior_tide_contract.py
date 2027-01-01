#!/usr/bin/env python3
"""TIDE visual-only source contract, pinned to the approved local O19 parent.

This is a static guard: preserved source is not proof of live Android rendering,
storage isolation, or behavior. Existing independent executable fixtures remain required.
"""
from pathlib import Path
import hashlib
import json
import re
import sys

ROOT=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
TOKEN_RE=re.compile(r'//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|[A-Za-z_$][\w$]*|\d+(?:\.\d+)?|[^\s]',re.S)
def tokens(s):
    return [m.group() for m in TOKEN_RE.finditer(s) if not m.group().startswith(("//","/*"))]
def bodies(s,name):
    out=[]
    for m in re.finditer(r"(?m)^ {4}(?:(?:public|protected|private|static|final|synchronized) +)*(?:[\w.$<>?,\[\]]+ +)"+re.escape(name)+r"\s*\([^)]*\)\s*\{",s):
        body=tokens(s[m.end()-1:])
        depth=0
        for i,t in enumerate(body):
            if t=="{":depth+=1
            if t=="}":
                depth-=1
                if depth==0:
                    out.append(body[:i+1]);break
    return out
def digest(b):
    return hashlib.sha256(b).hexdigest()

CONTRACT = json.loads(r"""
{
  "baseline": "9eca61796263e4000ae79b0d75fc16736ce44598",
  "hashes": {
    "TMessagesProj/src/main/java/com/exteragram/messenger/plugins/ui/PluginSettingsActivity.kt": "a26fbfdf6cf5e5c997f0628b267f4072b2c0efe9e5929b3a4cc3e84815dd725d",
    "TMessagesProj/src/main/java/com/exteragram/messenger/preferences/BasePreferencesActivity.kt": "c9412517f1a5874b05b6aede810418419db81dddfa74be881c90fcef357d830b",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/YumiConfig.java": "8ad9ad6b79a98e8364ab3a1e2162261459cae6c0d74f4683f9321e0a66778ecd",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/YumiDiagnostics.java": "e1536bfbac90fd5d87f7cd175fc64cbb9691e21192f8d7886d3fb4501cf138c1",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/EndOfTrackTimer.java": "7035b256b24495afeb68bc30bb22e08e770f747e4addc576067df9df04b1d8ec",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/EqualizerCurvePlan.java": "1f072c9ba648373062655a441609066b29f14773be2e568ee0cd59a1171a743d",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/FavoriteReferences.java": "b4b495778b0ff4bfc6e13b939dd858543cb5ed249ac1a3b78be52f9862e96354",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/FavoriteWriteQueue.java": "4db3e90ec96b1bac75f1ce9c2472a58e076405193589976f54403d2e4f63781e",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/LocalAudioMarks.java": "a443980a28024ec3e5792dbfe5572d03bab4b69498ae829fe30f72ee978ccbbf",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/YumiMusicLibrary.java": "581c57b64a1353684cf622d60d54683932a5518b128ac0cb8c12d9178307a901",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/YumiPlayerController.java": "2e5bc12f51611c846d51800ac8e506611ad3b4b0188a36282dac83c4ace56c52",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/YumiSleepTimerReceiver.java": "19574f38bde623f98e3885bbc800e6a7907af5ed9f125294e926c480d195dfc7",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/YumiSpotifyPlayer.java": "3123fc53b13999189f05a03affbd06483831cf8613bcdb29b9c7675fff0bb530",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/settings/YumiSettingsRegistry.java": "b39fa973218a7a42a4e0226192626cd0eeac1ac442037555d1895b13e9933834",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style/InterfaceStyle.java": "d7e4784d5266418d96d2420a455f665a311bece8ec95ca119b0e38a083e3db09",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style/InterfaceStyleSelection.java": "a51898867958dc18994da4d201e13602f4b2ce01f3a618b889b186ce629b72c8",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style/UiStyleManager.java": "99bda2d23e588649e2cf2c909c3ebe98ba291d34a8007319bc3828e8460ed628",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/style/UiVariantProfile.java": "ebdc5bae38ed68d43a523ad1346c0b9a3d74bc5633e0d722e92b01109068817e",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/ApkTransport.java": "a76e3bf1125883e74b321d29c461aa7055569b048fd69345e1f64c19a20615b7",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiDevUpdateManager.java": "8a66879f5bb787cd24b0b48b489015e2f78b624a7724dc57d6b2d78623b2384c",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiDownloadEngine.java": "5fa65d8111cccfd1a06674a55ba27d0eb61cb19717294252aed6a3b8813cff5c",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiUpdateApkChecks.java": "c3d495f2bc33eb0a6afb031c97deff1ea83eb7d091e4aa3ea19ff8d8d9690122",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiUpdateDownloadService.java": "364b6704d33062b8c495a6db825c96a18a48bdb55130220fa78d016c358cbdd8",
    "TMessagesProj/src/main/java/org/telegram/messenger/yumigram/update/YumiUpdateManager.java": "e195552e72c40af467c5495afa0f2e96c251a776bcae07678a8420e1ca0e1202",
    "TMessagesProj/src/main/java/org/telegram/ui/Components/UniversalFragment.java": "f2cc19a28fdb69b1bd074d7abafae9a3b83a09201ad9ad908e3bfca0846e6dd6"
  },
  "methods": {
    "TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java": {
      "pageForSearch": [
        "24f2f1c42f4c26f1edf7f3ff051a0ac3fcaab7486f7db66e4b66877bbaa06681",
        "c1aede5bd9cd240efcaf0a7265933d6e211473e19f6e854d6667120f77efb807"
      ],
      "openShortcut": [
        "bdb124c6416d6a878522bea7811228c402773b6463d01bfa4296549056c0cc1d"
      ],
      "openSetting": [
        "5fbe93f6b33f2e529f9ea0d0bc2307d717d9e2ca3033ab25f1630b773537ab96",
        "df741010f99d8682b2a8297d5b4424dfce7071fd22649af88e3bbbda6d1b127d"
      ],
      "openTarget": [
        "ff356ed8b22a00cfef5a8e2e140344d1ebf6da422896a198e0daac74e25eed60",
        "b79711293ba0a5673ddcef9ba68730c9a3ae1eb0e6b064f39bd1449d62880825"
      ],
      "isSettingsAccountCurrent": [
        "c052b4feb473ac3ea1db5ff89a0f2d5683b34be1e1c53b46c1b4a766b32bf14d"
      ],
      "isDashboardPollingCurrent": [
        "5c45942542844716e7ba65cd74d6e1922fb74d9ae49655044ea60be2aeaf42bd"
      ],
      "backupAccountIsCurrent": [
        "a3011c5daa0b4451f63aea9ecebe09625de5cdf2379b328cea963fb4499e5d29"
      ],
      "onActivityResultFragment": [
        "2377ec0eb947b931a8414f219a965dde037a9184af5393ae36e7b1d40a44b1eb"
      ],
      "showBackupPreview": [
        "c8c4ab04a690baa075aa597d05c4546df8465733df5a61421b890b6f0d446add"
      ],
      "confirmResetSection": [
        "2a54dbbfb759078e805b2b376428d58d103ba2a3434860d9c476b62d73978625"
      ],
      "beginBackupExport": [
        "48d7af6fbeee44dbf963d2aae9e0bac6117e24cbe427585cb9a1938a9026617e"
      ],
      "beginBackupImport": [
        "2acfded4ab05f081bf0480c23220f75b7f7ec869a0a52252c9f6c5124a6dabef"
      ],
      "onLongClick": [
        "9b5839b19a6bd35ce5993a2fdee9fb0b2b3fef74345845c290759cac3c2374b0"
      ]
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java": {
      "loadSlots": [
        "fb3346babe7366d08502c9d9220cfda329f8a7a7fa121c0ceb2effc12fff6712"
      ],
      "canPollReleaseStatus": [
        "ffb2fa7b798a3b790a849e94e169c20609a8106f6a89bb03be83c36e7777c860"
      ],
      "stopReleaseStatusPolling": [
        "a099d5fa75039538b11e7ecbcc8b66abb5bfab09bfd0c0001af62fd2a6b20247"
      ],
      "updateReleaseStatusPolling": [
        "0b941dd3a50dc4663ff35442903c08274d1a27ee4a8ee78867ba0113e1729c3d"
      ],
      "toggleFavorite": [
        "2cd35b38174d00d70bf803aa1fbe52a5eaca2ae790cc2c0402f387b52cf833a4"
      ],
      "isFavorite": [
        "096518056a73f9207772175a9dde534f6550038e351701380a948f4ce7f6e9b5"
      ],
      "hasCustomPreferences": [
        "37b781cea7483155f1cad4d0edf348761bfd097a1e5e4d533ecf7ba4ffd9d121"
      ],
      "resetPreferences": [
        "f53b4c701144fd66f2e875496bc2a5b2bf2015be155c2a473dc182fa67918b75"
      ],
      "matchesPreferences": [
        "8a1ea855f29d24d57b12806161243b0e77bc4bb45692842369505b8d2f046270"
      ],
      "editSlot": [
        "4a362c8b5c29f56e089ad346c2ee8a6f059b060384d1e37f19a49b8965c35823"
      ],
      "choose": [
        "3d1362d5680c97be97f1949b1eadc1e7f1ddce82d0aac53044a9f24fb8e0bea4"
      ],
      "toggleNowPlaying": [
        "ed63b01659ce09372078f323e671252c3008c4838907da2879af0184559ee945"
      ]
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsPage.java": {
      "revealSearchTarget": [
        "2d78a95d3a37def9ce139f686d8a57dff69152b026c4525c40ec816a7ae14dec"
      ],
      "locate": [
        "b2969e91126c5caca5bdd68536f858e54b15a2f311c6e537efbce9c7bcc89ca5"
      ],
      "locateId": [
        "13d4cce6349aad1db22bd0d09739fe0d87a0b91b5a88713704242c82fa4496af"
      ]
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiInterfaceSettingsActivity.java": {
      "searchFallbackItemId": [
        "60db46c78b9d295ad14bf3b7194e143df03078c5350f069ee405067b78e2cbad"
      ],
      "searchItemIdForHistoryTitle": [
        "d57baea8341550d63c85579ea6bf07f2d2006359a76021e3bcfe5aa0be6f0017"
      ],
      "searchItemIdForSetting": [
        "87cda3eaeffcb38f4aa6c6ee0cac5b690c4f5cf90a6b9b309fbe229a756b7614"
      ],
      "canEditCurrentSpaces": [
        "1b13db24cc8e47e1e25b44895c7704ffa6aba060344e7b3af4ad3253df871a2d"
      ],
      "whenSpacesReordered": [
        "f60709a89990aee9267ee8053318b5c4467fdbde303cd927663525264ebfd91b"
      ],
      "canEditSpace": [
        "3a38a655a298b8359545fbc404418e45d1b4241669b21ebdc9811a2ead2a3a5f"
      ],
      "stageStyle": [
        "c0d9b2575a2b6cbe93299858555c5d86278a364e8663b65d287e3b4d7ab285ac",
        "adcdf0bdc32ad3c0817ee2a9171c9fb4b180549775ffcb6dd6380d95231cd9c1"
      ],
      "onFragmentDestroy": [
        "6c05abeedc3bc4e68c54e905fd3833c742e33ff760668f177b371f3afee6e72b"
      ],
      "onLongClick": [
        "412df7d5dceee1822ae9bf6374737b8f4dea71e600b76bf8818eb4a2c28718f0"
      ]
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiPlayerSettingsActivity.java": {
      "searchItemIdForQuery": [
        "2ae5a05676c877d97a4d8d41343ec36490b69cc022e4a46ff9f58f07e82cba6d"
      ],
      "searchFallbackItemId": [
        "d7907a708b8ccc0d32d646addb512c82580379ea2452c850046e6244a0737da2",
        "3224fa4c1bb6cd529879f7c3b74d4ed8ff1f6e493553378e1ed0b3903c37069b"
      ],
      "startSleepTimer": [
        "9f35916c21a337d1a11297f90e5c51a7911f495c0effee91728b853160b1c23d"
      ],
      "onFragmentDestroy": [
        "cf2711b639f45b0ba619fce62a02bdabcd56843616ae35f124fae75c7ac89958"
      ],
      "onLongClick": [
        "c9059e586716ec5529831e62eac2413638a3fb964aea07d47637a5ec52c8db4e"
      ]
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiAiSettingsActivity.java": {
      "searchItemIdForQuery": [
        "6aede4a9fb39137585ac4a50f6da30ccaf622d395d7679c81463d28ee634577a"
      ],
      "searchFallbackItemId": [
        "4f2820f1c3cd5fb9bf5a9a7bc97912d32577fa4b8fe991a296eec2493da5a24e"
      ],
      "startLocalModelDownload": [
        "14d5f042098bfd77d9724bd88367147da98369fd4a11f0c1aa4148f935837147",
        "bf6e4114672ce686e8f7087b7e5f9969c16af09c9cd2a92a075f26fa93929631"
      ],
      "isDownloadUiCurrent": [
        "3f8a9700c619c2e8078bc8ec1120fcfe7b7a73ae47a1885d2fc8b5a11bb2eda8"
      ],
      "canShowDownloadNotice": [
        "19e7484825d4efcf8ce5bd2d2149dfe608919a62a600f7884f7514c2bcfce1a0"
      ],
      "onFragmentDestroy": [
        "4e1c4421a93650c6c525fd85c97bc0eb06cd80bf95165762d4012be5123d5691"
      ],
      "onLongClick": [
        "c9059e586716ec5529831e62eac2413638a3fb964aea07d47637a5ec52c8db4e"
      ]
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiUpdateActivity.java": {
      "searchItemIdForQuery": [
        "6b8a74285293513d998b2f2dfb52ef4495cb3c42c9417cc1dd31991e204f4937"
      ],
      "searchFallbackItemId": [
        "a9164c9d33ff01009dca734eeccf497c3593300ebb3cdfb489dba118561fa347"
      ],
      "canUpdateDownloadUi": [
        "358e458f01f7111123205c8bd26edcd374917cd4bd6f207e127a48e357251db9"
      ],
      "syncDownloadState": [
        "a6e9feb2417d4f48d60742a79208b86265f560fdb8fedc93ba1d72d4be935bf4"
      ],
      "checkForStableUpdate": [
        "cd234dd67dd0bd2403e759f8ac3c5de66fb6f28a29b63c9924c5f8598de2d935"
      ],
      "lookupDeveloperRun": [
        "30f8920f4d071ab2dd6884f00a731b5f0979ac33afaf3865c3b7a13dd4c678d3"
      ],
      "downloadDeveloperArtifact": [
        "08e8c55f61819bff7a756e1bf289a049f415949054035ab05cdbaabc50fe3cbf"
      ],
      "cancelDeveloperInstall": [
        "daa219efbb2bf23f09e5dabf9de5c8ff0068fa86afa17d27c96f81c183394552"
      ],
      "startDeveloperInstall": [
        "86dcad065098793de9aef919ad64bbb6b18023ff291de9cefb69d156b8f19853"
      ],
      "onFragmentDestroy": [
        "b52bd7068b4b9fa5c225fb4505d1b9cee86f80a5f789664f337b3fe881463381"
      ],
      "onLongClick": [
        "c9059e586716ec5529831e62eac2413638a3fb964aea07d47637a5ec52c8db4e"
      ]
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiMusicFavoritesActivity.java": {
      "reload": [
        "db03567119738d9e4c278b3d9fb4fd56de77bf5bd31e98bc5777f9c60859dcd1"
      ],
      "whenReordered": [
        "f217ed474b9385f721c072f5f116c4138cf0c2a689dedbb8d1a6334fa611cc08"
      ],
      "ownerCurrent": [
        "6335e328fb3d3c3f02fb916412704bd39cc6590e4e1b1567a7e0604aae885e17"
      ]
    }
  },
  "ids": {
    "TMessagesProj/src/main/java/org/telegram/ui/YumiUpdateActivity.java": {
      "ID_AUTO_CHECK": "1",
      "ID_CHECK_NOW": "2",
      "ID_DOWNLOAD_INSTALL": "3",
      "ID_DEV_TOKEN": "4",
      "ID_DEV_INSTALL": "5",
      "ID_CANCEL_DOWNLOAD": "6",
      "ID_PAUSE_DOWNLOAD": "7",
      "ID_ACTIONS": "8",
      "ID_RELEASE_HISTORY": "9",
      "ID_CANCEL_OTHER_DOWNLOAD": "10"
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiAiSettingsActivity.java": {
      "ID_AI_OPEN_COPILOT": "1",
      "ID_AI_ENABLED": "2",
      "ID_AI_AGENT_READ_CHAT": "10",
      "ID_AI_AGENT_SEND_MESSAGES": "11",
      "ID_AI_AGENT_SMART_REPLIES": "12",
      "ID_AI_VOICE_TRANSCRIPTION": "13",
      "ID_AI_AGENT_CHANGE_SETTINGS": "14",
      "ID_AI_AGENT_ACCESS_FILES": "15",
      "ID_AI_AGENT_READ_SETTINGS": "16",
      "ID_AI_MODE_TOGGLE": "20",
      "ID_AI_MODE_CLOUD": "ID_AI_MODE_TOGGLE",
      "ID_AI_MODE_LOCAL": "27",
      "ID_AI_GET_KEY": "21",
      "ID_AI_API_KEY": "22",
      "ID_AI_PRIMARY_MODEL": "23",
      "ID_AI_FALLBACK_MODEL": "24",
      "ID_AI_LOCAL_MODEL": "25",
      "ID_AI_DOWNLOAD_LOCAL": "26"
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java": {
      "ID_MENU_AI": "2",
      "ID_MENU_INTERFACE": "3",
      "ID_MENU_UPDATE": "4",
      "ID_PLUGINS": "5",
      "ID_EXTERAGRAM_ATTRIBUTION": "6",
      "ID_BADGES": "8",
      "ID_MENU_PLAYER": "7",
      "ID_PLUGIN_MENU_START": "1000",
      "ID_PLUGIN_SETTING_START": "20000",
      "ID_DIAGNOSTICS": "11",
      "ID_HISTORY": "12, ID_RESET = 13, ID_BACKUPS = 14",
      "ID_MENU_FAVORITES": "15"
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiPlayerSettingsActivity.java": {
      "ID_SPOTIFY_PLAYER": "1",
      "ID_DYNAMIC_COLOR": "2",
      "ID_ENHANCED_PLAYER": "3",
      "ID_EQUALIZER": "4",
      "ID_PRESETS": "6",
      "ID_FAVORITES": "7",
      "ID_SLEEP_TIMER": "5"
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiInterfaceSettingsActivity.java": {
      "ID_HIDE_STORIES": "10",
      "ID_HIDE_SPONSORED": "11",
      "ID_CONFIRM_VOICE_CALL": "12",
      "ID_PROFILE_V2": "13",
      "ID_TIKTOK_MEDIA": "14",
      "ID_TIKTOK_AUTO_CAPTION": "15",
      "ID_TIKTOK_CAROUSEL_AUDIO": "16",
      "ID_STYLE_MD3": "20",
      "ID_STYLE_GLASS": "21",
      "ID_STYLE_YUMI": "22",
      "ID_STYLE_STANDARD": "23",
      "ID_DENSITY_COMPACT": "30",
      "ID_DENSITY_COMFORTABLE": "31",
      "ID_DENSITY_SPACIOUS": "32",
      "ID_REDUCED_MOTION": "33",
      "ID_GLASS_EFFECTS": "34",
      "ID_AVATAR_DEFAULT": "35",
      "ID_AVATAR_CIRCLE": "36",
      "ID_AVATAR_SOFT_SQUARE": "37",
      "ID_VARIANT_PREVIEW": "38",
      "ID_MESSAGE_SHAPE_DEFAULT": "39",
      "ID_MESSAGE_SHAPE_COMPACT": "40",
      "ID_MESSAGE_SHAPE_ROUNDED": "41",
      "ID_EXPORT_PROFILE": "42",
      "ID_IMPORT_PROFILE": "43",
      "ID_RESET_PROFILE": "44",
      "ID_SAVE_PRESET": "45",
      "ID_APPLY_INTERFACE_STYLE": "46",
      "ID_PROFILE_HEADER_DEFAULT": "47",
      "ID_PROFILE_HEADER_COMPACT": "48",
      "ID_PROFILE_HEADER_IDENTITY": "49",
      "ID_PROFILE_HEADER_COVER": "50",
      "ID_TEXT_SCALE_COMPACT": "51",
      "ID_TEXT_SCALE_DEFAULT": "52",
      "ID_TEXT_SCALE_LARGE": "53",
      "ID_TOGGLE_SPACE_REORDER": "54",
      "ID_DISCARD_INTERFACE_STYLE": "55",
      "ID_PRESET_BASE": "1000",
      "ID_YUMI_SPACE_BASE": "10000",
      "ID_YUMI_SPACE_VISIBLE_BASE": "20000",
      "ID_YUMI_SPACE_ICON_BASE": "30000"
    },
    "TMessagesProj/src/main/java/org/telegram/ui/YumiMusicFavoritesActivity.java": {},
    "TMessagesProj/src/main/java/org/telegram/ui/YumiDiagnosticsActivity.java": {}
  }
}
""")
errors=[]
checks=0
def check(condition,label):
    global checks
    checks+=1
    if not condition: errors.append(label)

for rel,expected in CONTRACT["hashes"].items():
    path=ROOT/rel
    raw = path.read_bytes() if path.is_file() else b""
    # T8 adds precisely one local patch adapter. Every previous updater byte stays pinned.
    if rel.endswith("/YumiUpdateManager.java"):
        patch_adapter = b'    /** Only a digest-checked, same-signer local patch can use the equal-version handoff. */\n    static InstallResult installVerifiedLocalPatch(Activity activity, YumiPatchImporter.Ready patch,\n                                                   BooleanSupplier stillCurrent) {\n        if (activity == null || patch == null || !patch.stillCurrent(activity)) return InstallResult.APK_CHANGED;\n        return launchInstaller(activity, patch.apk, true, () -> stillCurrent.getAsBoolean() && patch.stillCurrent(activity));\n    }\n\n'
        if patch_adapter in raw:
            check(raw.count(patch_adapter) == 1, "T8 local patch adapter unique")
            raw = raw.replace(patch_adapter, b"", 1)
    # T13 reviewed precise cancellation acceptance/owner guards; the T8
    # same-signer adapter still strips exactly once above. All other protected
    # runtime and persistence bytes remain pinned to O19.
    if rel.endswith("/YumiUpdateDownloadService.java"):
        expected = "3d7033c89b52139b606856477086a265a0f54e0969c41218e9081a5b5fe01482"
    if rel.endswith("/YumiUpdateManager.java"):
        # T14 admission baseline 180b2fc1a5c06ec29bd97adfedd885e07b373966abfdd90bd5f198fb0c00d1e8.
        # Layered Yumior: queue admission rollback and callback isolation;
        # 27 admission, 35 presentation, 148 inherited checks. HTTP/JSON
        # worker unchanged; exact T8 adapter uniqueness check retained above.
        expected = "a729564154b7548884275c600b48bb448d2f2cd0d03615b3adab00a940c30b9f"
    check(path.is_file() and digest(raw)==expected,"Protected O19 persistence/runtime/ABI: "+rel)
# T3 scoped dialog visual-only alternatives, reviewed against exact O19 bodies and
# patch SHA 41a5c669d380d1744bc4cc9ca3858e28720e1eb343c0cc5d3d049c64e76b5db0.
# The only token changes are native AlertDialog.Builder provider arguments:
# Interface onLongClick: replace getResourceProvider() in three constructors.
# Player sleep timer and AI local model download: add tideDialogProvider() in
# one existing constructor each. Do not strip provider or other tokens globally.
T3_DIALOG_METHOD_HASHES = {
    ("YumiInterfaceSettingsActivity.java", "onLongClick"): [
        "9607e2d112ccac83af1c29dce6a981f736514d187403780dd536f7d142b49914"],
    ("YumiPlayerSettingsActivity.java", "startSleepTimer"): [
        "1adc52d384c0fd59c1df77ea1e8c8dcf457f9b4ede69b8406dbfaf09914a05db"],
    ("YumiAiSettingsActivity.java", "startLocalModelDownload"): [
        "14d5f042098bfd77d9724bd88367147da98369fd4a11f0c1aa4148f935837147",
        "26a06e41ffd4014fa0aa65843e24beb95f35e58dd65f8bca444f406be7f83030"],
}
has_t3_dialogs = "final org.telegram.ui.ActionBar.Theme.ResourcesProvider tideDialogProvider()" in (ROOT/"TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsPage.java").read_text()
# T3 hub chrome patch SHA 36ed72e064514bca1570418833c96b59762c08ba229528c2abb1940ba597fad8.
# Independently diffed against O19: only native Builder or badge gallery provider
# arguments change. No callback body, account check, persistence or action changed.
T3_HUB_CHROME_METHOD_HASHES = {
    ("YumiSettingsActivity.java", "openShortcut"): ["8cef8f8ec25f9ae016f6914cfa0a002391df2ec91aca08eaa405e1c489cfa6c3"],
    ("YumiSettingsActivity.java", "onActivityResultFragment"): ["08ebb93f5c6d49d43450ab6fe64a51c7e700abc7b196e92d64067ba46bca95df"],
    ("YumiSettingsActivity.java", "showBackupPreview"): ["76107470e9b32f7fe1ecda0ed2364df09c431a65d5d2f23d4b5c7afd3347fc63"],
    ("YumiSettingsActivity.java", "confirmResetSection"): ["cea721356f028dc1fe5303ef7eb3fb95e9e0422e4d0f9e06eaddc560357b2e8b"],
    ("YumiSettingsActivity.java", "onLongClick"): ["0715baa8071c7f36babea9066fb545237bc92b561bdcd183cd6822a8e33f9463"],
    ("YumiDashboard.java", "editSlot"): ["9cac7d66bc6d0b9d547d960a3628ed520e974d92ade3b17de87667ddba18da05"],
    ("YumiDashboard.java", "choose"): ["6cbd9a8904b5888e7f5ebbbd741130edc54097a8f6594c1ff6fb3aa846f28ba8"],
}
has_t3_hub_chrome = "Theme.ResourcesProvider tideProvider()" in (ROOT/"TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java").read_text()
# T4 intentional registry exact-key correction: use targetKey when present,
# otherwise preserve localized targetQuery. Reviewed one-line change and actual
# 80/80 registry route fixture (before 76/80); no other method tokens changed.
T4_AI_ROUTE_HASHES = [
    "24f2f1c42f4c26f1edf7f3ff051a0ac3fcaab7486f7db66e4b66877bbaa06681",
    "c5504d9ef20557346372322b9f764a07e168cebf38ad2910283fa73392a8ace0",
]
has_t4_groups = "private void appendTideChoice(" in (ROOT/"TMessagesProj/src/main/java/org/telegram/ui/YumiInterfaceSettingsActivity.java").read_text()
# T10 explicitly reviewed action/lifecycle differences; independent native route
# and model regression fixtures exercise these exact changed paths. Other hashes stay pinned.
T10_REVIEWED_METHOD_HASHES = {
    ('YumiSettingsActivity.java', 'onLongClick'): ['dc6728d3fff3b0da5f6ae114173a2f16f7eaf3ee0f1e26a83ec024844811d729'],  # Pin toggle once + non-modal feedback
    ('YumiInterfaceSettingsActivity.java', 'onLongClick'): ['5c352392d202b6a4acef2f01141948555f16319051049cdadb87b9e3f858eb9f'],  # T13 attached page/account owner, fresh folder list, dismiss before transition
    ('YumiPlayerSettingsActivity.java', 'startSleepTimer'): ['da2346135de104caddd0317d63af58426ea6609a42d8fe0a2f5970484d841df0'],  # Inline validated timer form
    ('YumiPlayerSettingsActivity.java', 'onFragmentDestroy'): ['f1928392d168e9ba4a32392fcc73800442aca6df6ec5ed38db12f93aac55bd64'],  # Retire timer and cached control lifecycle
    ('YumiAiSettingsActivity.java', 'startLocalModelDownload'): ['14d5f042098bfd77d9724bd88367147da98369fd4a11f0c1aa4148f935837147', '0ac3ddda3e3fc2eba98e27c18f6323e0ce79b713e60a007b9413891b97f6c2c0'],  # Truthful preparation/owner state
    ('YumiUpdateActivity.java', 'syncDownloadState'): ['c217154a9ccb9f81fe8f545a53e87483a4b12f0d328667b9d5131b42474edd2c'],  # Measured progress formatting only
    ('YumiUpdateActivity.java', 'downloadDeveloperArtifact'): ['8e3f79a1222652854644992569f8dc2d1150bb5a9027c0850236d2dbfef13fc7'],  # Measured progress formatting only
    ('YumiMusicFavoritesActivity.java', 'reload'): ['e6a1b9aafacd06139d48c071b7e1c81926e2d6518b99327b75004ca1cb1d6ea8'],  # Owner-scoped favorite display
    ('YumiMusicFavoritesActivity.java', 'whenReordered'): ['92ad4839817f025a2ba005f4496aab967b339cac40959177c14f0f340783dd6c'],  # Exact current document permutation
}
# T11: reviewed modal ownership, stable search and asynchronous update routes.
T11_REVIEWED_METHOD_HASHES = {
    ('YumiSettingsActivity.java', 'showBackupPreview'): ['a19c35adab0144125a7198166a8ead2dd80fe66c0199b33b78879a4ced139114'],  # Retire old modal before review/mutation
    ('YumiSettingsActivity.java', 'confirmResetSection'): ['129c642c36e310f9c722393cd29db1515dbfc077863e3c958c870403a9988af0'],  # Retire old confirmation before applying
    ('YumiSettingsActivity.java', 'onLongClick'): ['10f99b96f6c59191b2ee5f9ee3ce0636cc4d74fecd93472b4d46864966dd0de6'],  # Dismiss source and verify current owner before action
    ('YumiDashboard.java', 'stopReleaseStatusPolling'): ['047ac47905fb91f7e6daafa99bfe93522285732a4377c4ecac3d57ecde554b4e'],  # Invalidate async release snapshot
    ('YumiSettingsPage.java', 'revealSearchTarget'): ['d744b25cc94564313dde6e683e3ecab5aa13d8e24dcea4a9bf9a5f69d2574e8f'],  # Resolve stable row and current page/account
    ('YumiUpdateActivity.java', 'syncDownloadState'): ['91a80b386e65d85c9b5d3cbbaf028519eb48b6c365eaa369856ca3ecef53e24d'],  # Owner-bound background metadata, current memory progress
    ('YumiUpdateActivity.java', 'checkForStableUpdate'): ['989fc38d3c7188d21fe0c38b6df8f64863ad66ed9bc21b417e55e186f1a9e431'],  # Invalidate prior asset generation
    ('YumiUpdateActivity.java', 'onFragmentDestroy'): ['f3459a549435e8b7a1abc80205da9c51e0ab22b15337d5d818fd3ce123918d79'],  # Retire metadata request after destruction
}
# T13: native AI confirmation is bound to the attached owner and retired
# before the same existing deletion action; destruction closes owned modal.
T13_REVIEWED_METHOD_HASHES = {
    ('YumiInterfaceSettingsActivity.java', 'onFragmentDestroy'): ['8c44cf0ed689a662e2eb0c895b568581a242a563ca5a7bc277445a30f8409c9f'],  # Invalidate pending Studio selection before original cleanup
    ('YumiAiSettingsActivity.java', 'startLocalModelDownload'): ['ec4185e0938c3c5a8a0023572ce679733e427e9d1fd7cc0e96b2efa59ace136e', 'aac6d22efe9772adec286cf42cb91a091f1cf4deb96e364684cceb1f6de70975'],
    ('YumiAiSettingsActivity.java', 'onFragmentDestroy'): ['b5b2203453a1cc0a60b96ae198f7a0c9391e27766d7df9dcfbd1c2ea34e4a1a9'],
}
# T15 independently reviewed picker ownership and shared measured track.
T15_REVIEWED_METHOD_HASHES = {('YumiUpdateActivity.java', 'downloadDeveloperArtifact'): ['7084bf4987b6de534548184064f6d9310324324c2167697925ce9537aa5639fd'], ('YumiSettingsActivity.java', 'backupAccountIsCurrent'): ['dc1864295e5bac182cadf60e751d062788b57a2fed120157854b62cb76c551f0'], ('YumiSettingsActivity.java', 'onActivityResultFragment'): ['78a99f30ba2126ea5a451238a3d504ef37924c0984202e2d11281c533d39c14d'], ('YumiSettingsActivity.java', 'showBackupPreview'): ['c11635c702e9d0b0098674122a5461e82ccae693fc1df0b78b0a2107762b1e64'], ('YumiSettingsActivity.java', 'beginBackupExport'): ['8d241b52aecebbc285fdeb50d866f93fa562d0fb35775e4f9c98135727c2d84f'], ('YumiSettingsActivity.java', 'beginBackupImport'): ['16dc856b3dd3a6d58f74a3204113fa355743b1568f0013cce881220cefbcd19a']}
# T16 reviewed exact shortcut dialog ownership and current favorite queue snapshot.
T16_REVIEWED_METHOD_HASHES = {('YumiDashboard.java', 'editSlot'): ['c99cfdf83283eb82e9d46677c878e8b612fccddc07d45056037686ada2258efa'], ('YumiDashboard.java', 'choose'): ['f083558b7c9657ea3385ed397879c6818e6de912e87dd49addb7120e303e562b'], ('YumiMusicFavoritesActivity.java', 'reload'): ['ca13e785b5a0248407c2d50a18b9d1015f11467172c43cb94708cd1edc35931f']}
# T17 reviewed exact view-bound actions and developer transfer UI owner.
T17_REVIEWED_METHOD_HASHES = {('YumiDashboard.java', 'toggleNowPlaying'): ['1eff5f673c7890187e971bd5e0d64de5edb65e6a52ca622bdb3747bfba20a904'], ('YumiSettingsActivity.java', 'showBackupPreview'): ['0cdc5829d8dbdc429ec4fc207d856cc77726f90d3752941ce7ffe2aa5538d442'], ('YumiSettingsActivity.java', 'confirmResetSection'): ['f43cf1a07812f61c64a1e8602fa94831a241e22ad7ccc017b3595d5c5cbcc49d'], ('YumiSettingsActivity.java', 'onLongClick'): ['a638bfccf37ab3448a4673d354f2908be354e14c135abc40e59d9486abf921f8'], ('YumiUpdateActivity.java', 'lookupDeveloperRun'): ['b0c824df6c9d56ef970dc5c085801948534f17a4c8c5a99fef6f5abe9c834aed'], ('YumiUpdateActivity.java', 'downloadDeveloperArtifact'): ['63a31413dd8c8e1eae2485f4c0cde1a7db834eb4f45d960130ec362eb8e0fa92'], ('YumiUpdateActivity.java', 'onFragmentDestroy'): ['2aa76181ad9c8fc4bba6fd89a949d0d8d079a77714ca523dc1b09608c8ecc934'], ('YumiUpdateActivity.java', 'startDeveloperInstall'): ['d18f6c119bca178e7f37d2c18b91b68fd18c90402a84d5f13c3ee27f387b9083']}
# T22 build correction: item callbacks take DialogInterface; dismissal is checked by the owner.
T22_REVIEWED_METHOD_HASHES = {('YumiInterfaceSettingsActivity.java', 'onLongClick'): ['da1933f42f42793e75cda67680a4f7e7dd05c503504d39902ace41ee675eca93']}
# Layered Yumior: explicit Cloud/Local radios replace the legacy generic mode
# action. A hidden engine-specific result now reveals the actionable alternate
# mode (and the master switch when AI is disabled); query/registry matching
# remains pinned to the original O19 digest. Executed by
# check_yumior_ai_engine_choices.py independently of this fingerprint.
YUMIOR_LAYERED_AI_ROUTE_HASHES = {
    ('YumiAiSettingsActivity.java', 'searchFallbackItemId'): ['009c94802d4e207b495ffbdafe3c8f0ede1744bd8eac315ab4305dd353162515'],
}
# Y2 reviewed presentation guards: no polling without visible panel/track,
# no old dashboard owner or hidden row actions, retire AI hero on destruction,
# and focused Chat/TikTok details must not dispatch full Studio long-clicks.
# Independent exact owner/search, modal, AI lifecycle and focused-route fixtures
# cover these narrow changes. No persistence/runtime baseline is rehashed.
YUMIOR_Y2_METHOD_HASHES = {
    ('YumiSettingsActivity.java', 'isDashboardPollingCurrent'): ['d12fa00c23f65e9770a11c23a205312b16816e2f98c8fb73ae3c03c3a0d5291d'],
    ('YumiSettingsActivity.java', 'onLongClick'): ['a64cf79c57d9be542ba251b25e7417df872116f1166971eae99da3599a5cc1b6'],
    ('YumiDashboard.java', 'canPollReleaseStatus'): ['74b71130870587bdc930b6ceb57625c75178ad098f06f82a359374899982f717'],
    ('YumiAiSettingsActivity.java', 'onFragmentDestroy'): ['7ec7b197d3b57c0b00833ad50f0f7701aafafa74a0a57e829140db49d5e49a25'],
    ('YumiInterfaceSettingsActivity.java', 'onLongClick'): ['3ca0e88ef95bd6593b021398b2b3160026261090e678959df9fcda1c3fbbd5e4'],
}
for rel,expected in CONTRACT["methods"].items():
    src=(ROOT/rel).read_text()
    for name,hashes in expected.items():
        actual=[digest("\0".join(b).encode()) for b in bodies(src,name)]
        key=(rel.split("/")[-1],name)
        expected_hashes=T3_DIALOG_METHOD_HASHES.get(key,hashes) if has_t3_dialogs else hashes
        if has_t3_hub_chrome: expected_hashes=T3_HUB_CHROME_METHOD_HASHES.get(key,expected_hashes)
        if has_t4_groups and key==("YumiSettingsActivity.java","pageForSearch"): expected_hashes=T4_AI_ROUTE_HASHES
        expected_hashes = T10_REVIEWED_METHOD_HASHES.get(key, expected_hashes)
        expected_hashes = T11_REVIEWED_METHOD_HASHES.get(key, expected_hashes)
        expected_hashes = T13_REVIEWED_METHOD_HASHES.get(key, expected_hashes)
        expected_hashes = T15_REVIEWED_METHOD_HASHES.get(key, expected_hashes)
        expected_hashes = T16_REVIEWED_METHOD_HASHES.get(key, expected_hashes)
        expected_hashes = T17_REVIEWED_METHOD_HASHES.get(key, expected_hashes)
        expected_hashes = T22_REVIEWED_METHOD_HASHES.get(key, expected_hashes)
        expected_hashes = YUMIOR_LAYERED_AI_ROUTE_HASHES.get(key, expected_hashes)
        expected_hashes = YUMIOR_Y2_METHOD_HASHES.get(key, expected_hashes)
        check(actual==expected_hashes,"Protected action/lifecycle method: "+key[0]+"."+name)
for rel,expected in CONTRACT["ids"].items():
    src=(ROOT/rel).read_text()
    found=dict(re.findall(r"\b(?:static\s+final|final\s+static)\s+int\s+(ID_[A-Z0-9_]+)\s*=\s*([^;]+);",src))
    for k,v in expected.items():
        check(found.get(k)==v,"Stable route/item id: "+rel.split("/")[-1]+"."+k)
base=ROOT/"TMessagesProj/src/main/java/org/telegram/ui"
dashboard=(base/"YumiDashboard.java").read_text()
interface=(base/"YumiInterfaceSettingsActivity.java").read_text()
player=(base/"YumiPlayerSettingsActivity.java").read_text()
ai=(base/"YumiAiSettingsActivity.java").read_text()
eq=(base/"YumiEqualizerView.java").read_text()
hub=(base/"YumiSettingsActivity.java").read_text()
def contains(text,needles,label):
    for s in needles:
        check(s in text,label+": "+s)
contains(dashboard,['slots = new int[3]','"yumi_home_" + preferenceOwner','"slot" + account','"shortcut" + i','"favoriteSettings"','owner.isSettingsAccountCurrent()'], "Fixed owner-bound shortcuts")
contains(interface,["InterfaceStyleSelection styleSelection","selectedStyle != currentStyle","currentStyle != InterfaceStyle.STANDARD_TELEGRAM","ID_APPLY_INTERFACE_STYLE","ID_DISCARD_INTERFACE_STYLE","styleSelection.takeForApply","styleSelection.discard","UiStyleManager.setStyle"], "Stage/apply conditional widget routes")
contains(player,["YumiConfig.isSpotifyPlayerEnabled()","YumiConfig.isEqualizerEnabled()","YumiPlayerController.curve()","curve == null","curve.presets.length","ID_SLEEP_TIMER","ID_FAVORITES"],"Player conditional routes")
contains(eq,["curve.max - curve.min","curve.gain[i] - curve.min","position + curve.min"],"EQ native device gain range")
contains(ai,["YumiConfig.isAiEnabled()","YumiConfig.isLocalAi()","YumiConfig.isAiAgentReadChatEnabled","YumiConfig.isAiAgentSendMessagesEnabled"], "AI disabled and mode gating")
contains(hub,["YumiInterfaceSettingsActivity","YumiPlayerSettingsActivity","YumiMusicFavoritesActivity","YumiAiSettingsActivity","YumiUpdateActivity","YumiDiagnosticsActivity","PluginsActivity","UserBadgeSpan.showGallery","showHistory","beginBackupExport","beginBackupImport","confirmResetSection"],"Existing settings route accessibility")
# Safety scope of built-in native file changes. Retired keys can remain as
# quarantine/legacy-schema constants in registry, not in newly authored UI.
for path in list(base.glob("Yumi*Settings*.java"))+[base/"YumiDashboard.java",base/"YumiPlayerSettingsActivity.java",base/"YumiAiSettingsActivity.java"]:
    src=path.read_text()
    for key in ("YumiGhostMode","YumiAntiDelete","YumiOneTimeMedia","save_secret_media","ghost_mode","anti_delete"):
        check(key not in src,"No retired privacy UI restored: "+path.name+" "+key)
if errors:
    print("FAIL: %d/%d static checks:"%(len(errors),checks))
    for e in errors: print(" -",e)
    raise SystemExit(1)
print("PASS: %d O19 TIDE source-contract checks; no Android runtime claims."%checks)
