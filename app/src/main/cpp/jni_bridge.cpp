/*
 * jni_bridge -- online.fujinet.go.studio2.core.Native, over studio2session.h
 * and display.h. No behaviour lives here beyond marshalling and one lock.
 *
 * The lock: starting and stopping the machine takes it alone; a call that
 * needs the machine takes it shared and gives up when it cannot have it at
 * once, so the UI thread never waits for a start.
 *
 * Copyright (C) 2026 Thomas Cherryhomes
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#include <android/log.h>
#include <android/native_window_jni.h>
#include <jni.h>
#include <sys/system_properties.h>

#include <atomic>
#include <cstdio>
#include <cstdlib>
#include <mutex>
#include <shared_mutex>
#include <string>
#include <vector>

extern "C" {
#include "fujinet_cart.h"
#include "studio2session.h"
extern int studio2_cart_patience_us;           // studio2/fujinet_cart.c: an atomic there
}
#include "android_pads.h"
#include "audio_android.h"
#include "display.h"

#define FN(ret, name) \
  extern "C" JNIEXPORT ret JNICALL Java_online_fujinet_go_studio2_core_Native_##name

namespace {

studio2session* g = nullptr;             // made once, never freed
std::shared_timed_mutex g_machine;

struct Machine {                       // the machine is there and stays there
  std::shared_lock<std::shared_timed_mutex> lock{g_machine, std::try_to_lock};
  explicit operator bool() const { return g && lock.owns_lock() && studio2session_is_running(g); }
};

std::string Str(JNIEnv* env, jstring s) {
  if (!s) return "";
  const char* c = env->GetStringUTFChars(s, nullptr);
  std::string r(c ? c : "");
  if (c) env->ReleaseStringUTFChars(s, c);
  return r;
}

// Not NewStringUTF: it aborts on bytes that are not UTF-8, and a log or a file
// name can hold any.
jstring JStr(JNIEnv* env, const std::string& s) {
  std::u16string out;
  out.reserve(s.size());
  for (size_t i = 0; i < s.size();) {
    const auto c = static_cast<unsigned char>(s[i]);
    const int n = c < 0x80 ? 1 : (c >> 5) == 6 ? 2 : (c >> 4) == 14 ? 3 : (c >> 3) == 30 ? 4 : 0;
    uint32_t cp = n == 1 ? c : n ? c & (0x7F >> n) : 0;
    bool ok = n && i + n <= s.size();
    for (int k = 1; ok && k < n; ++k) {
      const auto d = static_cast<unsigned char>(s[i + k]);
      ok = (d & 0xC0) == 0x80;
      cp = cp << 6 | (d & 0x3F);
    }
    if (!ok || cp > 0x10FFFF) { out.push_back(0xFFFD); ++i; continue; }
    if (cp >= 0x10000) {
      out.push_back(static_cast<char16_t>(0xD800 + ((cp - 0x10000) >> 10)));
      out.push_back(static_cast<char16_t>(0xDC00 + ((cp - 0x10000) & 0x3FF)));
    } else out.push_back(static_cast<char16_t>(cp));
    i += n;
  }
  return env->NewString(reinterpret_cast<const jchar*>(out.data()), static_cast<jsize>(out.size()));
}
jstring JStr(JNIEnv* env, const char* s) { return s ? JStr(env, std::string(s)) : nullptr; }

jboolean B(bool v) { return v ? JNI_TRUE : JNI_FALSE; }

}  // namespace

/* ---- lifecycle (on the session's worker thread) ----------------------------- */

FN(jboolean, create)(JNIEnv* env, jobject, jstring config_dir, jstring data_dir) {
  if (g) return JNI_TRUE;
  const std::string config = Str(env, config_dir), data = Str(env, data_dir);
  studio2session_paths paths{};
  paths.config_dir = config.c_str();
  paths.data_dir = data.c_str();
  paths.fujinet_lib = "libfujinet.so";            // the app's own, by the linker's search
  g = studio2session_new(&paths);
  if (g) {
    display::SetOptions(studio2session_get_int(g, "smooth", 0), studio2session_get_int(g, "aspect", 0) == 0,
                        studio2session_get_int(g, "border", 0));
    AudioSetVolume(studio2session_get_int(g, "volume", 100));
    display::Start(g);
  }
  return B(g);
}

namespace {
bool Start() {
  // for measuring: adb shell setprop debug.studio2.patience 0, then start the app
  char us[PROP_VALUE_MAX] = "";
  if (__system_property_get("debug.studio2.patience", us) > 0) studio2_cart_patience_us = std::atoi(us);
  display::MachineStarting();
  if (studio2session_start(g, nullptr) == 0) return true;
  display::MachineStopped();
  studio2session_stop(g);
  return false;
}
void Stop() {
  studio2session_stop(g);
  display::MachineStopped();
}
}  // namespace

FN(jboolean, start)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  return B(g && (studio2session_is_running(g) || Start()));
}
/* What the settings say now: a power cycle, or a new start for FujiNet's. */
FN(jboolean, restart)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  if (!g) return JNI_FALSE;
  if (!studio2session_is_running(g)) return B(Start());
  return B(studio2session_restart(g) == 0);
}
/* A cartridge file into the slot, and the console off and on; "" is CONFIG. */
FN(jboolean, insert)(JNIEnv* env, jobject, jstring path) {
  const std::string file = Str(env, path);
  const std::unique_lock lock(g_machine);
  if (!g || !studio2session_is_running(g)) return JNI_FALSE;
  return B((file.empty() ? studio2session_reset_to_config(g) : studio2session_load_cart(g, file.c_str())) == 0);
}
FN(void, stop)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  if (!g) return;
  Stop();
  studio2session_settings_flush(g);
}

FN(jboolean, isRunning)(JNIEnv*, jobject) { return B(g && studio2session_is_running(g)); }
FN(jstring, lastError)(JNIEnv* env, jobject) { return JStr(env, g ? studio2session_last_error(g) : "no session"); }

/* The console's CLEAR key, for a moment. */
FN(void, clear)(JNIEnv*, jobject) { if (const Machine m; m) studio2session_clear(g); }

/* Null when these bytes can be a cartridge, else why they cannot. */
FN(jstring, cartProblem)(JNIEnv* env, jobject, jbyteArray image) {
  const jsize n = env->GetArrayLength(image);
  std::vector<uint8_t> bytes(static_cast<size_t>(n));
  env->GetByteArrayRegion(image, 0, n, reinterpret_cast<jbyte*>(bytes.data()));
  char why[256] = "";
  if (studio2_cart_check_image(bytes.data(), static_cast<uint32_t>(n), nullptr, why, sizeof why)) return nullptr;
  return JStr(env, why);
}

/* ---- BIOS files: the app has its own, and the user's come before it ------------- */

FN(jint, biosCount)(JNIEnv*, jobject) { return studio2session_bios_count(); }
FN(jstring, biosTitle)(JNIEnv* env, jobject, jint i) {
  const studio2_bios_info* b = studio2session_bios_info(i);
  return JStr(env, b ? b->desc : nullptr);
}
FN(jstring, biosFile)(JNIEnv* env, jobject, jint i) {
  const studio2_bios_info* b = studio2session_bios_info(i);
  return JStr(env, b && g ? std::string(studio2session_roms_path(g)) + "/" + b->file : std::string());
}
FN(jboolean, biosAvailable)(JNIEnv*, jobject, jint i) { return B(g && studio2session_bios_available(g, i)); }
/* Known by size and CRC-32, whatever it is called. */
FN(jboolean, isBios)(JNIEnv* env, jobject, jstring path) { return B(studio2session_media_is_bios(Str(env, path).c_str())); }
/* A line for the user, "+" before it when something was imported. */
FN(jstring, biosImport)(JNIEnv* env, jobject, jstring path) {
  char msg[512] = "";
  const bool ok = g && studio2session_import_bios(g, Str(env, path).c_str(), msg, sizeof msg) >= 0;
  return JStr(env, (ok ? "+" : "-") + std::string(msg));
}

/* ---- picture and sound ------------------------------------------------------- */

FN(void, setSurface)(JNIEnv* env, jobject, jobject surface) {
  display::SetWindow(surface ? ANativeWindow_fromSurface(env, surface) : nullptr);
}
FN(void, setSurfaceSize)(JNIEnv*, jobject, jint w, jint h) { display::SetSize(w, h); }
FN(void, setDisplayOptions)(JNIEnv*, jobject, jboolean smooth, jboolean aspect, jboolean border) {
  if (g) {
    studio2session_set_int(g, "smooth", smooth ? 1 : 0);
    studio2session_set_int(g, "aspect", aspect ? 0 : 1);
    studio2session_set_int(g, "border", border ? 1 : 0);
  }
  display::SetOptions(smooth, aspect, border);
}
FN(void, setVisible)(JNIEnv*, jobject, jboolean on) { display::SetVisible(on); }
FN(jstring, report)(JNIEnv* env, jobject) { return JStr(env, g ? display::Report() : ""); }
FN(jlong, frameCount)(JNIEnv*, jobject) { return g ? static_cast<jlong>(studio2session_frame_count(g)) : 0; }
FN(jintArray, screenshot)(JNIEnv* env, jobject) {
  if (!g) return nullptr;
  constexpr jsize n = STUDIO2SESSION_FB_WIDTH * STUDIO2SESSION_FB_HEIGHT;
  std::vector<uint32_t> px(n);
  uint64_t serial = 0;
  if (!studio2session_copy_frame(g, px.data(), &serial)) return nullptr;
  for (auto& p : px) p |= 0xFF000000u;
  jintArray out = env->NewIntArray(n);
  if (out) env->SetIntArrayRegion(out, 0, n, reinterpret_cast<const jint*>(px.data()));
  return out;
}
FN(void, setVolume)(JNIEnv*, jobject, jint percent) {
  if (g) studio2session_set_int(g, "volume", percent);
  AudioSetVolume(percent);
}
FN(void, setGain)(JNIEnv*, jobject, jfloat gain) { AudioSetGain(gain); }

/* ---- settings ------------------------------------------------------------------ */

FN(jint, getInt)(JNIEnv* env, jobject, jstring key, jint def) {
  return g ? studio2session_get_int(g, Str(env, key).c_str(), def) : def;
}
FN(void, setInt)(JNIEnv* env, jobject, jstring key, jint value) {
  if (g) studio2session_set_int(g, Str(env, key).c_str(), value);
}
FN(jstring, getStr)(JNIEnv* env, jobject, jstring key, jstring def) {
  const std::string d = Str(env, def);
  return JStr(env, g ? studio2session_get_str(g, Str(env, key).c_str(), d.c_str()) : d.c_str());
}
FN(void, setStr)(JNIEnv* env, jobject, jstring key, jstring value) {
  if (g) studio2session_set_str(g, Str(env, key).c_str(), Str(env, value).c_str());
}
FN(void, flush)(JNIEnv*, jobject) { if (g) studio2session_settings_flush(g); }

/* ---- input ---------------------------------------------------------------------- */

FN(void, press)(JNIEnv*, jobject, jint target, jboolean down) { if (g) studio2session_press(g, target, down); }
/* All that touch and a remote hold of a keypad: bit n is key n. */
FN(void, hold)(JNIEnv*, jobject, jint pad, jint mask) {
  if (g) studio2session_pointer_set(g, pad, static_cast<unsigned>(mask));
}
FN(void, releaseAll)(JNIEnv*, jobject) {
  if (!g) return;
  studio2session_release_all(g);
  studio2session_release_pointer(g);
}
FN(void, setAnalog)(JNIEnv*, jobject, jboolean on) { if (g) studio2session_set_analog(g, on); }

/* What the keypads' art follows, in one call: the keys held on A and B, CLEAR,
 * the pad generation, running, the cartridge's CRC, the FujiNet link, the kind
 * of cartridge, and whether it waits for a BIOS. */
FN(void, controls)(JNIEnv* env, jobject, jintArray out) {
  jint v[9] = {};
  if (g) {
    for (int p = 0; p < 2; ++p) v[p] = static_cast<jint>(studio2session_buttons_held(g, p));
    v[2] = studio2session_switch_held(g, STUDIO2_SW_CLEAR);
    v[3] = static_cast<jint>(studio2session_gamepad_generation(g));
    v[6] = -1;
    if (const Machine m; m) {
      v[4] = 1;
      v[5] = static_cast<jint>(studio2session_cart_crc(g));
      v[6] = studio2session_fujinet_link(g);
      v[7] = studio2session_cart_kind(g);
      v[8] = studio2session_needs_bios(g);
    }
  }
  env->SetIntArrayRegion(out, 0, 9, v);
}
FN(jboolean, key)(JNIEnv*, jobject, jint keysym, jboolean down, jboolean ctrl) {
  if (!g || (ctrl && down)) return JNI_FALSE;
  const auto sym = static_cast<uint32_t>(keysym);
  if (const int act = studio2session_key_sysaction(g, sym); act >= 0) {
    if (down && act != STUDIO2_SYSACT_DEBUG_STOP) studio2session_sysaction_post(g, act);
    return B(act != STUDIO2_SYSACT_DEBUG_STOP);
  }
  return B(studio2session_key(g, sym, down));
}

FN(jint, keysymFromEvdev)(JNIEnv*, jobject, jint code) {
  return static_cast<jint>(studio2session_keysym_from_evdev(static_cast<unsigned>(code)));
}
FN(jstring, keysymName)(JNIEnv* env, jobject, jint keysym) {
  char name[64] = "";
  studio2session_keysym_name(static_cast<uint32_t>(keysym), name, sizeof name);
  return JStr(env, name);
}
FN(jboolean, keyReserved)(JNIEnv*, jobject, jint keysym) {
  return B(keysym == STUDIO2_KEYSYM_F9 || keysym == STUDIO2_KEYSYM_F11 || keysym == STUDIO2_KEYSYM_F12);
}

/* ---- bindings --------------------------------------------------------------------- */

FN(jstring, targetName)(JNIEnv* env, jobject, jint target) { return JStr(env, studio2_target_name(target)); }
FN(jint, bindingKey)(JNIEnv*, jobject, jint target) {
  return g ? static_cast<jint>(studio2session_binding_get(g, target).keysym) : 0;
}
FN(jint, bindingButton)(JNIEnv*, jobject, jint target) {
  return g ? studio2session_binding_get(g, target).button : STUDIO2_PAD_BTN_NONE;
}
/* Both answer with the control it was taken from, or "". */
FN(jstring, bindKey)(JNIEnv* env, jobject, jint target, jint keysym) {
  char stolen[128] = "";
  if (g) studio2session_binding_set_key(g, target, static_cast<uint32_t>(keysym), stolen, sizeof stolen);
  return JStr(env, stolen);
}
FN(jstring, bindButton)(JNIEnv* env, jobject, jint target, jint button) {
  char stolen[128] = "";
  if (g) studio2session_binding_set_button(g, target, button, stolen, sizeof stolen);
  return JStr(env, stolen);
}
FN(void, bindingClear)(JNIEnv*, jobject, jint target) { if (g) studio2session_binding_clear(g, target); }
/* The button that presses it now: A and B change places in a FujiNet game. */
FN(jint, padButtonNow)(JNIEnv*, jobject, jint target) { return g ? studio2session_pad_button(g, target) : STUDIO2_PAD_BTN_NONE; }
FN(void, bindingsReset)(JNIEnv*, jobject) { if (g) studio2session_bindings_reset(g); }
FN(jstring, padButtonName)(JNIEnv* env, jobject, jint button) { return JStr(env, studio2_pad_button_name(button)); }

/* ---- gamepads ---------------------------------------------------------------------- */

FN(void, padAdded)(JNIEnv* env, jobject, jint device, jstring name, jstring descriptor, jboolean mapped) {
  android_pads::Added(device, Str(env, name), Str(env, descriptor), mapped);
}
FN(void, padRemoved)(JNIEnv*, jobject, jint device) { android_pads::Removed(device); }
FN(void, padButton)(JNIEnv*, jobject, jint device, jint button, jboolean down) {
  android_pads::Button(device, button, down);
}
FN(void, padAxes)(JNIEnv* env, jobject, jint device, jfloatArray axes) {
  float v[8] = {};
  env->GetFloatArrayRegion(axes, 0, 8, v);
  android_pads::Axes(device, v);
}
FN(void, padsRelease)(JNIEnv*, jobject) { android_pads::ReleaseAll(); }

FN(jint, padCount)(JNIEnv*, jobject) { const Machine m; return m ? studio2session_gamepad_count(g) : 0; }
FN(jstring, padName)(JNIEnv* env, jobject, jint i) {
  char name[128] = "";
  if (const Machine m; m) studio2session_gamepad_name(g, i, name, sizeof name);
  return JStr(env, name);
}
FN(void, padAssign)(JNIEnv*, jobject, jint i, jint port) { if (const Machine m; m) studio2session_gamepad_assign(g, i, port); }
FN(jint, padAssignment)(JNIEnv*, jobject, jint i) { const Machine m; return m ? studio2session_gamepad_assignment(g, i) : -1; }
FN(jint, padPort)(JNIEnv*, jobject, jint i) { const Machine m; return m ? studio2session_gamepad_effective_port(g, i) : -1; }
FN(jstring, padEvent)(JNIEnv* env, jobject) {
  char text[160] = "";
  if (g) studio2session_gamepad_last_event(g, text, sizeof text);
  return JStr(env, text);
}
FN(void, captureBegin)(JNIEnv*, jobject) { if (const Machine m; m) studio2session_gamepad_capture_begin(g); }
FN(void, captureCancel)(JNIEnv*, jobject) { if (const Machine m; m) studio2session_gamepad_capture_cancel(g); }
/* The captured button, or -2 while there is none. */
FN(jint, capturePoll)(JNIEnv*, jobject) {
  int button = -2;
  if (const Machine m; m && !studio2session_gamepad_capture_poll(g, &button)) button = -2;
  return button;
}

/* The system actions that a key or a pad's button asked for: bit n is
 * studio2_sysaction n. */
FN(jint, takeSysaction)(JNIEnv*, jobject) {
  jint asked = 0;
  for (int act = 0; g && studio2session_sysaction_take(g, &act);) asked |= 1 << act;
  return asked;
}

/* ---- FujiNet -------------------------------------------------------------------------- */

FN(jboolean, fujinetRunning)(JNIEnv*, jobject) { return B(g && studio2session_fujinet_running(g)); }
FN(jboolean, fujinetExternal)(JNIEnv*, jobject) { return B(g && studio2session_fujinet_external(g)); }
FN(jstring, fujinetEndpoint)(JNIEnv* env, jobject) { return JStr(env, g ? studio2session_boip_endpoint(g) : ""); }
FN(jstring, webUiUrl)(JNIEnv* env, jobject) { return JStr(env, g ? studio2session_fujinet_webui_url(g) : ""); }
FN(jstring, fujinetLog)(JNIEnv* env, jobject) {
  std::vector<char> text(256 * 1024);
  if (g) studio2session_fujinet_copy_log(g, text.data(), static_cast<int>(text.size()));
  return JStr(env, text.data());
}
FN(jboolean, fujinetRestart)(JNIEnv*, jobject) {
  const std::shared_lock lock(g_machine);
  return B(g && studio2session_fujinet_restart(g) == 0);
}
/* FujiNet's own web page restarts it by ending it. */
FN(jboolean, fujinetEnded)(JNIEnv*, jobject) { const Machine m; return B(m && studio2session_fujinet_ended(g)); }
FN(jboolean, validHostPort)(JNIEnv* env, jobject, jstring text) {
  char host[80];
  int port;
  return B(studio2session_parse_hostport(Str(env, text).c_str(), host, sizeof host, &port) == 0);
}
