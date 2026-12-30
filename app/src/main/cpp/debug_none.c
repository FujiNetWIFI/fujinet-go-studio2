/*
 * debug_none -- the debugger's side of the session, in an app without one.
 *
 * Copyright (C) 2026 Thomas Cherryhomes
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#include <stddef.h>

#include "session_internal.h"
#include "studio2debug.h"

studio2debug *studio2debug_get(studio2session *s) { (void)s; return NULL; }
void studio2debug_attach(studio2debug *d) { (void)d; }
void studio2debug_stop(studio2debug *d) { (void)d; }
void studio2debug_trace_fujinet(struct studio2session *s) { (void)s; }
void studio2debug_before_power_cycle(struct studio2session *s) { (void)s; }
void studio2debug_after_power_cycle(struct studio2session *s) { (void)s; }
void studio2debug_destroy(struct studio2session *s) { (void)s; }
