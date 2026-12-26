#!/usr/bin/env python3
"""Source contract test against approved O19 dispatch/config baseline hashes; not a device test."""
from pathlib import Path
import re, sys, hashlib, json
candidate = Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
def digest(v): return hashlib.sha256(json.dumps(v,ensure_ascii=False,separators=(',',':')).encode()).hexdigest()
# Exact O19 source contract (9eca61796263e4000ae79b0d75fc16736ce44598).
contract = {'YumiInterfaceSettingsActivity': {'methods': {'protected void onClick(': 'a3c6dfdebc655850e5fcc500ec8d180242f21daf356c6f925fbe72997b046060', 'protected boolean onLongClick(': '9c2127e41c70f0b9d7296cf4dbff90b34e4ca99190f6b138e40f9de72616d459'}, 'ids': 'bc77f5374f923bd3356994e20e0cfc0ccddaad17f6eb82b2e706e97830aeb210', 'tokens': '8313fd15e174d5ba11d1c250f929fa77317ce727eb2be921d2103445d5e83bbc'}, 'YumiPlayerSettingsActivity': {'methods': {'protected void onClick(': 'b065eaa89c182a26ed0a4284aa0e711ef8d6e0c9d2bc847801eda77c23a7780b', 'protected boolean onLongClick(': '7a1ba7f35e74d300e8994d694e85bde95d798d46769e3de03185e23efbcc3626'}, 'ids': '29ed6916a50c1383af866da06c87d4d96811095dca842dc1ed8c0cd900681ec0', 'tokens': '1801213f68ff32574db7a26e7d95cc40a9e745c9ccdf5c81714f137e7f5dba79'}, 'YumiAiSettingsActivity': {'methods': {'protected void onClick(': '1de87e62347d3866812408513232ad585e199ab5090c1c592664c34b61c45feb', 'protected boolean onLongClick(': '7a1ba7f35e74d300e8994d694e85bde95d798d46769e3de03185e23efbcc3626'}, 'ids': '74d2649f43dc277a7cdc9b98d26cd1cfb4846d1ef55114c19f5ec47988f81157', 'tokens': 'bec5cfe530289c8631781992e420507549b671aac09e40c3c52104653064c19b'}, 'YumiUpdateActivity': {'methods': {'protected void onClick(': '1ed73440f30ac93a11916363de5ad67c0fb268474f14d8ad43d72197212873d3', 'protected boolean onLongClick(': '7a1ba7f35e74d300e8994d694e85bde95d798d46769e3de03185e23efbcc3626'}, 'ids': '524e40155e88ef09b48e3de31d8d6260bad3f69634a9e4783f7734c8e22fdac3', 'tokens': 'db851c8d7d987c5d5c220cd8d8c04a880596cd34d4f5f6bbeae5d7541f41de67'}, 'YumiMusicFavoritesActivity': {'methods': {'protected void onClick(': '4c8e974bd74ad676c6ad3fb326a68103e958bca35feb82fb72ce4bd721a721e2', 'protected boolean onLongClick(': '135f8fe2144c867a2e26d4e04d233dd663fa8a90be98bc348e3c46263c76fa83'}, 'ids': '63ec7acdc4a911bbd41f82fbd760f44f10a5754d493d1f2752aecdc3a85fc758', 'tokens': '4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945'}, 'YumiDiagnosticsActivity': {'methods': {'protected void onClick(': 'f76c9135752cc142abb7e6b9a9a2f30b08eb5ee9d7b6699a4c6a815037e65151', 'protected boolean onLongClick(': 'eaa2d18adf6b5e569e81f5a59b5d35f315ffabf4398088d2454bc3ebd44ac06c'}, 'ids': 'aa7953ca397d4316643247b01f4edf4780271edaf617689731e1437a816ceb86', 'tokens': '4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945'}}
prefix = 'TMessagesProj/src/main/java/org/telegram/ui/'
checks=0
def ck(b, label):
 global checks
 assert b, label
 checks+=1
def src(tree,name):
 f=tree/(prefix+name+'.java')
 return f.read_text()
def method(s,needle):
 start=s.index(needle); i=s.index('{',start); level=1
 # Existing source bodies use curly braces inside strings only if paired; compare source exactly.
 for j in range(i+1,len(s)):
  level += (s[j]=='{') - (s[j]=='}')
  if level==0: return s[start:j+1]
 raise AssertionError(needle)
# T3 wave4 SHA41a5c669… verified provider-only replacements/additions in
# native AlertDialog.Builder calls. No callback statements, keys, confirmation text,
# or account/mutation actions changed. Exact source hashes, not broad normalization.
# YumiUpdateActivity uses android.app.AlertDialog (platform int theme overload),
# so its two original one-argument constructors remain pinned to O19.
t3_dispatch = {
 ('YumiInterfaceSettingsActivity', 'protected void onClick('): '157f2d2dd53726b4dd88b3592488a97e5d8895bed9c99acf77762333d5103323',
 ('YumiInterfaceSettingsActivity', 'protected boolean onLongClick('): '3a2053a222de1cf074b1768e6c6ab5c216c4f4fc970b806571e22fe375eeef7d',
 ('YumiPlayerSettingsActivity', 'protected void onClick('): '6140f76de8d0cb8e761d46d7cf572a07127a357216d9667a0678606e7742180e',
 ('YumiAiSettingsActivity', 'protected void onClick('): 'f04ee7e8b845abeaf577f8d23feb11188f7ef2793134484764cbe37b006f2847',  # T13 scoped modal retirement
 ('YumiMusicFavoritesActivity', 'protected boolean onLongClick('): '581f9c2a4779d7e9a1e78377530fbe4ab7c5e355c434d2055c43032cfe29b59a',
 ('YumiDiagnosticsActivity', 'protected void onClick('): 'ea8c638106248616d8c8ef0ccd2e88c9b8f24c46a20179b6651950578c3fa596',
}
has_t3_dialogs = 'final org.telegram.ui.ActionBar.Theme.ResourcesProvider tideDialogProvider()' in src(candidate,'YumiSettingsPage')
# T4 exact grouped-native wrapper guard. Original onClick dispatch unchanged
# except for rejecting the synthetic wrapper row itself, never its original radios.
# Existing action token sequence retains every old token, adding only five style
# getters and one profile getter for owner/stale/fit checks, no setters.
has_t4_groups = 'private void appendTideChoice(' in src(candidate,'YumiInterfaceSettingsActivity')
t4_dispatch = {
 ('YumiInterfaceSettingsActivity','protected void onClick('): '6df28f736bfbc1e3f95cd7eea66981a24b3e12467f4978d43bc21d0073a4bec3',
}
t4_config_tokens = {
 'YumiInterfaceSettingsActivity':'c199b16820fbf42a9d143da41b07892804f2c66e74f85971cccebc776453f5c4',
}
# T10: reviewed sequential native import/preset confirmation, no changed actions.
t10_dispatch = {
 ('YumiUpdateActivity','protected void onClick('): '04bf56e6f7518f8b792efdd583c5b4a8f16b6c40667e4d2a7230ddfc2abb6cc8', # T13 immutable displayed update action tickets, same async read/installer
 ('YumiPlayerSettingsActivity','protected void onClick('): '7405b741be5f6f33376304dca600cab690ce9296178004a3ab9b12e1db9059ce',
 ('YumiMusicFavoritesActivity','protected void onClick('): '93b0151eb31eb7dd31649f301b5d30c99a3d4ff1454eedcc786df26b0ab181cc',
 ('YumiMusicFavoritesActivity','protected boolean onLongClick('): '172892a57f4df9a53e138afee95a4dbe36b80bfe81087fdfe81554b8232fa940',
 ('YumiInterfaceSettingsActivity','protected void onClick('): 'b70c8e7d963410eacba0830ea3d6d81879ad0e9b0d1334817eb2306deb2064c8', # T13 scoped reset guard
 ('YumiInterfaceSettingsActivity','protected boolean onLongClick('): '8d3b1a200b466890cdaaf4f50333bae29f94a66519681be0334ba47428cffa92', # T22 typed item callbacks; owner retains dismissal check
}
t10_token_hashes = {
 'YumiInterfaceSettingsActivity':'63f53af590a913508f159249131f17684bfce2ca2ee1b7d918e5e323b6ca6617', # T13 exact: reset and preview owner style reads; setter sequence unchanged
 'YumiAiSettingsActivity':'3c3f9720d353a0122e406d32b55b6ca8b78f0de1b07737bf71ab00de2a1f884c',
 'YumiPlayerSettingsActivity':'b8b31f416ed6a3cf2f898691c5d5ca92fa265f05bb4d2e28176e38d36afe764b', # T13 consolidates one duplicate isSleepTimerActive read into the lifecycle scheduler; setters unchanged
}
pages=['YumiInterfaceSettingsActivity','YumiPlayerSettingsActivity','YumiAiSettingsActivity','YumiUpdateActivity','YumiMusicFavoritesActivity','YumiDiagnosticsActivity']
for p in pages:
 new=src(candidate,p)
 # Existing onClick/onLongClick dispatch and all declared ID constants are unmodified.
 for needle, fingerprint in contract[p]['methods'].items():
  expected=t3_dispatch.get((p,needle),fingerprint) if has_t3_dialogs else fingerprint
  if has_t4_groups: expected=t4_dispatch.get((p,needle),expected)
  expected=t10_dispatch.get((p,needle),expected)
  body=method(new,needle)
  if p=='YumiUpdateActivity' and needle=='protected void onClick(':
   route = '            case ID_OPEN_PATCH:\n                org.telegram.messenger.yumigram.update.YumiPatchImportActivity.openPicker(getParentActivity());\n                break;\n'
   if route in body:
    ck(body.count(route)==1, 'T8 patch route unique')
    body=body.replace(route,'',1)
   body=body.replace('downloadProgress = YumiLocale.getString(R.string.YumiUpdatePreparingDownload);','downloadProgress = "0%";',1)
   body=body.replace('                devProgressBar.setVisibility(View.INVISIBLE);\n','',1)
   body=body.replace('devProgressBar.setPercent(-1);','devProgressBar.setProgress(0);',1)
  ck(digest(body)==expected,p+' dispatch '+needle)
 ids=lambda x:re.findall(r'private static final int [A-Z][A-Z_0-9]+\s*=[^;]+;',x)
 declared=ids(new)
 if p=='YumiUpdateActivity' and 'private static final int ID_OPEN_PATCH = 11;' in declared:
  ck(declared.count('private static final int ID_OPEN_PATCH = 11;')==1,'T8 patch ID unique')
  declared.remove('private static final int ID_OPEN_PATCH = 11;')
 ck(digest(declared)==contract[p]['ids'],p+' all IDs')
 ck('YumiorPageDecoration.flatten(listView)' in new,p+' flattened local body')
 ck('addTideSeam(items)' not in new and 'tideDecoration.addTo(items' not in new,p+' no ornamental spacer')
for p in pages:
 new=src(candidate,p)
 # Every stored configuration getter/setter/registry action remains in the same sequence.
 tokens=lambda x:re.findall(r'(?:YumiConfig|YumiSettingsRegistry|UiStyleManager|YumiPlayerController)\.[a-zA-Z0-9_]+\(',x)
 # Hub stage adds one read of current style; old updateHero uses no new config calls.
 b=tokens(new)
 if p=='YumiInterfaceSettingsActivity':
  b.remove('UiStyleManager.getCurrent(')
 expected=t4_config_tokens.get(p,contract[p]['tokens']) if has_t4_groups else contract[p]['tokens']
 expected=t10_token_hashes.get(p,expected)
 ck(digest(b)==expected,p+' config and actions')
 ck('whiteSectionStart(' not in new and 'whiteSectionEnd(' not in new,p+' no white sections')
new=src(candidate,'YumiInterfaceSettingsActivity')
ck('page.styleSelection.stage(style, UiStyleManager.getCurrent());' in method(new,'static YumiInterfaceSettingsActivity forStylePreview('),'picker-local stage')
ck('setCurrent(' not in method(new,'static YumiInterfaceSettingsActivity forStylePreview('),'no hub persistence')
ck('if (selectedStyle != currentStyle)' in new and 'else if (currentStyle != InterfaceStyle.STANDARD_TELEGRAM)' in new,'staged condition unchanged')
ck('if (currentStyle == InterfaceStyle.LIQUID_GLASS_IOS)' in new,'glass conditional')
ck('if (currentStyle == InterfaceStyle.YUMI)' in new,'spaces conditional')
ck('if (YumiConfig.isTikTokMediaEnabled())' in new,'media dependent controls')
for p in ['YumiMusicFavoritesActivity','YumiDiagnosticsActivity']:
 ck('extends UniversalFragment' in src(candidate,p),p+' superclass unchanged')
 ck('tideDecoration.addTo' not in src(candidate,p),p+' no query-dependent spacer')
new=src(candidate,'YumiPlayerSettingsActivity')
ck('YumiEqualizerView.forTide(getContext(), curve, refreshBands, getResourceProvider())' in new,'settings EQ opt-in')
ck('if (YumiConfig.isSpotifyPlayerEnabled())' in new,'dependent Spotify colors')
ck('if (YumiConfig.isEqualizerEnabled())' in new and 'if (curve == null)' in new,'actual curve guard')
eq=src(candidate,'YumiEqualizerView')
ck('for (int i = 0; i < curve.gain.length; i++)' in eq,'real band count')
ck('seek.setMax(curve.max - curve.min)' in eq and 'curve.adjust(band, value)' in eq,'real gain bounds/action')
ck('if (!tideSettings) return;' in eq,'legacy EQ theme callback no-op')
ck('this(context, curve, reload, textColor, accentColor, false, 0, null)' in eq,'legacy constructor unchanged path')
ck('dp(YumiorTokens.MIN_TARGET_DP)' in eq,'tide sliders touch targets')
ck('if (areaGrad == null || lastPlotH != height)' in eq and 'plot = null;' in eq and 'new LinearGradient(' in eq,'legacy gradient intact, scoped graph omitted')
basePage=src(candidate,'YumiSettingsPage')
ck('setYumiTideControlsEnabled(true)' in basePage,'native base opt-in')
decor=src(candidate,'Components/yumior/YumiorPageDecoration')
for s in ['SeamView','asCustomShadow','LayerDrawable']:
 ck(s not in decor,'no decorative adapter row '+s)
ck('getYumiTideControlsProvider()' in decor,'scoped provider')
ck('setSectionsDrawBackground(false)' in decor or 'disableSections()' in decor,'visual card paint scoped removal')
pluginPath='TMessagesProj/src/main/java/com/exteragram/messenger/plugins/ui/PluginsActivity.kt'
plugin=(candidate/pluginPath).read_text()
ck('listView.adapter?.setYumiTideControlsEnabled(true)' in plugin,'native plugin manager')
print(f'PASS {checks} source contract checks (no Android runtime claim)')
