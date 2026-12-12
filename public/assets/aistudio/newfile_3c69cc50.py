#!/usr/bin/env python3
# -*- coding: utf-8 -*-

"""
◈ OJANTHA PREMIUM SYSTEM ◈
Instagram & Telegram Automation Suite
Version: v3.1 • PREMIUM ENHANCED
"""

import os
import re
import sys
import json
import base64
import asyncio
import logging
import shutil
import requests
import time
import signal as _signal
from pathlib import Path
from datetime import datetime
from telethon import TelegramClient, errors

# ═══════════════════════════════════════════════════════════════════
#  RICH IMPORTS
# ═══════════════════════════════════════════════════════════════════
from rich.console import Console
from rich.panel import Panel
from rich.table import Table
from rich.prompt import Prompt
from rich.text import Text
from rich.align import Align
from rich.theme import Theme
from rich.columns import Columns
from rich.progress import (
    Progress, SpinnerColumn, BarColumn, TextColumn,
    TimeElapsedColumn, MofNCompleteColumn
)
from rich.box import DOUBLE, ROUNDED, HEAVY, MINIMAL, SIMPLE_HEAD
from rich import box

# ═══════════════════════════════════════════════════════════════════
#  CONFIGURATION
# ═══════════════════════════════════════════════════════════════════
OUT_DIR         = Path("/sdcard/tusli")
COOKIE_FILE     = OUT_DIR / "cookies.txt"
USED_FILE       = OUT_DIR / "used.txt"
LOGIN_FAILED    = OUT_DIR / "login_failed.txt"      # ← NEW
LOG_FILE        = OUT_DIR / "bot.log"
LIVE_OUT        = OUT_DIR / "live_cookies.txt"
DEAD_OUT        = OUT_DIR / "dead_cookies.txt"
BACKUP_DIR      = OUT_DIR / "backups"

OUT_DIR.mkdir(parents=True, exist_ok=True)
BACKUP_DIR.mkdir(parents=True, exist_ok=True)

TARGET_BOT   = "@Taskl1_bot"
API_ID       = 35334157
API_HASH     = "81915937fdbba9dd6a6c837afeaadc84"
PHONE        = "8801929501559"
SESSION_NAME = "kahsjahdjajsh"
TWO_FA_KEY   = "6L5I LJTD OPUG MAFB"

VERSION = "v3.1 • PREMIUM ENHANCED"

# ═══════════════════════════════════════════════════════════════════
#  THEME + CONSOLE
# ═══════════════════════════════════════════════════════════════════
custom_theme = Theme({
    "info":      "bold cyan",
    "success":   "bold green",
    "warning":   "bold yellow",
    "error":     "bold red",
    "highlight": "bold magenta",
    "muted":     "dim white",
    "gold":      "bold #FFD700",
    "purple":    "bold #A78BFA",
    "pink":      "bold #F472B6",
    "blue":      "bold #60A5FA",
})
console = Console(theme=custom_theme, highlight=False)

STATUS = {
    "ok": 0,
    "fail": 0,
    "login_fail": 0,        # ← NEW counter
    "start_time": datetime.now(),
    "current_action": "Idle",
    "current_task": "—",
    "log_messages": []
}

# ═══════════════════════════════════════════════════════════════════
#  UI: BANNER
# ═══════════════════════════════════════════════════════════════════
def build_banner() -> Panel:
    art = r"""
[bold #60A5FA]  ╔═══════════════════════════════════════════════════════════════╗
[bold #A78BFA]  ║   ██████╗      ██╗ █████╗ ███╗   ██╗████████╗██╗  ██╗ █████╗  ║
[bold #C084FC]  ║  ██╔═══██╗     ██║██╔══██╗████╗  ██║╚══██╔══╝██║  ██║██╔══██╗ ║
[bold #F472B6]  ║  ██║   ██║     ██║███████║██╔██╗ ██║   ██║   ███████║███████║ ║
[bold #FB7185]  ║  ██║   ██║██   ██║██╔══██║██║╚██╗██║   ██║   ██╔══██║██╔══██║ ║
[bold #FBBF24]  ║  ╚██████╔╝╚█████╔╝██║  ██║██║ ╚████║   ██║   ██║  ██║██║  ██║ ║
[bold #F59E0B]  ║   ╚═════╝  ╚════╝ ╚═╝  ╚═╝╚═╝  ╚═══╝   ╚═╝   ╚═╝  ╚═╝╚═╝  ╚═╝ ║
[bold #60A5FA]  ╚═══════════════════════════════════════════════════════════════╝[/]
[dim #94A3B8]     ◆ INSTAGRAM & TELEGRAM AUTOMATION SUITE ◆  [bold #FBBF24]PREMIUM EDITION[/][/]
    """
    return Panel(
        Align.center(Text.from_markup(art)),
        border_style="#A78BFA",
        box=DOUBLE,
        padding=(0, 1),
        title="[bold #FBBF24]◈ OJANTHA PREMIUM SYSTEM ◈[/]",
        subtitle=f"[dim #94A3B8]{VERSION}[/]",
    )

def print_banner():
    os.system('clear')
    console.print(build_banner())
    console.print()

def _uptime_str():
    delta = datetime.now() - STATUS["start_time"]
    total = int(delta.total_seconds())
    h, m, s = total // 3600, (total % 3600) // 60, total % 60
    return f"{h:02d}:{m:02d}:{s:02d}"

def _success_rate():
    total = STATUS["ok"] + STATUS["fail"] + STATUS["login_fail"]
    if total == 0: return 0
    return int((STATUS["ok"] / total) * 100)

def _progress_bar(pct: int, width: int = 20) -> str:
    filled = int(width * pct / 100)
    bar = "█" * filled + "[dim #334155]" + "░" * (width - filled) + "[/]"
    color = "#10B981" if pct >= 70 else "#F59E0B" if pct >= 40 else "#EF4444"
    return f"[{color}]{bar}[/] [{color}]{pct}%[/]"

def add_log(msg_type, msg):
    ts = datetime.now().strftime("%H:%M:%S")
    color_map = {"ok": "#10B981", "err": "#EF4444", "info": "#60A5FA", "warn": "#F59E0B"}
    icon_map  = {"ok": "✔", "err": "✘", "info": "◉", "warn": "⚠"}
    entry = f"[dim #64748B]{ts}[/]  [{color_map.get(msg_type, 'white')}]{icon_map.get(msg_type,'•')}[/]  {msg}"
    STATUS["log_messages"].append(entry)
    if len(STATUS["log_messages"]) > 8:
        STATUS["log_messages"].pop(0)
    draw_bot_dashboard()

def draw_bot_dashboard():
    os.system('clear')
    console.print(build_banner())

    stats = Table(show_header=False, box=box.SIMPLE, padding=(0, 1), expand=True)
    stats.add_column(style="#94A3B8", no_wrap=True)
    stats.add_column(style="bold white")

    stats.add_row("◈ Status",   f"[#60A5FA]{STATUS['current_action']}[/]")
    stats.add_row("◈ Task",     f"[#F472B6]{STATUS['current_task']}[/]")
    stats.add_row("◈ Uptime",   f"[#A78BFA]{_uptime_str()}[/]")
    stats.add_row("◈ Success",  f"[#10B981]{STATUS['ok']}[/] [dim]/ 20[/]")
    stats.add_row("◈ Failed",   f"[#EF4444]{STATUS['fail']}[/]")
    stats.add_row("◈ Login✘",   f"[#F59E0B]{STATUS['login_fail']}[/]")   # ← NEW row
    stats.add_row("◈ Win Rate", _progress_bar(_success_rate()))

    stats_panel = Panel(
        Align.center(stats),
        title="[bold #10B981]◆ SYSTEM STATUS ◆[/]",
        border_style="#10B981",
        box=ROUNDED,
        height=13,
    )

    log_text = "\n".join(STATUS["log_messages"]) if STATUS["log_messages"] else "[dim #64748B]Awaiting activity...[/]"
    log_panel = Panel(
        log_text,
        title="[bold #60A5FA]◆ LIVE ACTIVITY ◆[/]",
        border_style="#60A5FA",
        box=ROUNDED,
        height=13,
    )

    console.print(Columns([log_panel, stats_panel], expand=True, equal=False))
    console.print(
        Panel(
            Align.center(
                f"[dim #94A3B8]◈ Press [bold red]CTRL+C[/] to stop ◈  |  [/]"
                f"[dim #475569]{datetime.now().strftime('%Y-%m-%d %H:%M:%S')}[/]"
            ),
            border_style="#334155",
            box=MINIMAL,
        )
    )

# ═══════════════════════════════════════════════════════════════════
#  COOKIE MANAGEMENT  (ENHANCED)
# ═══════════════════════════════════════════════════════════════════
def backup_cookie_file():
    """Create a timestamped backup of the cookie file."""
    if COOKIE_FILE.exists():
        ts = datetime.now().strftime("%Y%m%d_%H%M%S")
        backup = BACKUP_DIR / f"cookies_backup_{ts}.txt"
        try:
            shutil.copy2(COOKIE_FILE, backup)
        except Exception:
            pass

def load_cookies():
    if not COOKIE_FILE.exists(): return []
    with open(COOKIE_FILE, "r", encoding="utf-8", errors="ignore") as f:
        lines = f.readlines()
    valid = []
    for line in lines:
        line = line.strip()
        if "sessionid=" in line:
            start = line.find("datr=") if "datr=" in line else line.find("sessionid=")
            valid.append(line[start:])
    return valid

def remove_cookie_line(cookie: str, reason: str = "used"):
    """
    Remove cookie from main file, then append to the correct output file
    based on `reason`:
        - used          → used.txt
        - login_failed  → login_failed.txt   ← NEW
        - dead          → dead_cookies.txt
    """
    cookies = load_cookies()
    cookies = [c for c in cookies if c.strip() != cookie.strip()]
    with open(COOKIE_FILE, "w", encoding="utf-8") as f:
        f.write("\n".join(cookies) + "\n" if cookies else "")

    if reason == "login_failed":
        target = LOGIN_FAILED
    elif reason == "dead":
        target = DEAD_OUT
    else:
        target = USED_FILE

    with open(target, "a", encoding="utf-8") as f:
        f.write(cookie.strip() + "\n")

# ═══════════════════════════════════════════════════════════════════
#  INSTAGRAM API
# ═══════════════════════════════════════════════════════════════════
class IG:
    @staticmethod
    def extract_sessionid(raw: str) -> str:
        m = re.search(r"sessionid=([^;\s]+)", raw.strip())
        return m.group(1).strip() if m else raw.strip()

    @staticmethod
    def to_bearer(sessionid: str) -> str:
        uid = sessionid.replace("%3A", ":").split(":")[0]
        payload = json.dumps({"ds_user_id": uid, "sessionid": sessionid})
        return "Bearer IGT:2:" + base64.b64encode(payload.encode()).decode()

    @staticmethod
    def validate(sid: str) -> bool:
        parts = sid.replace("%3A", ":").split(":")
        return len(parts) >= 3 and parts[0].isdigit()

    @staticmethod
    async def get_info(sessionid: str, full_cookie: str):
        def _fetch():
            bearer = IG.to_bearer(sessionid)
            headers = {
                'User-Agent': 'Mozilla/5.0', 'Accept': '*/*', 'authorization': bearer,
                'x-ig-app-id': '936619743392459', 'Origin': 'https://www.instagram.com',
                'Cookie': full_cookie
            }
            try:
                r = requests.get('https://www.instagram.com/api/v1/accounts/edit/web_form_data/',
                                 headers=headers, timeout=15)
                if not r.text.strip().startswith('{'): return {"status": False, "message": "Server non-JSON"}
                data = r.json()
                if not data.get("form_data"): return {"status": False, "message": "login failed"}
                u = data.get("form_data", {})
                return {"status": True, "username": u.get("username",""),
                        "email": u.get("email","") or "", "phone_number": u.get("phone_number","") or ""}
            except Exception as e:
                return {"status": False, "message": str(e)}
        return await asyncio.to_thread(_fetch)

    @staticmethod
    async def change_profile(sessionid, info, new_username, new_first_name, full_cookie):
        def _post():
            bearer = IG.to_bearer(sessionid)
            uid = sessionid.replace("%3A", ":").split(":")[0]
            csrf_match = re.search(r'csrftoken=([^;]+)', full_cookie)
            csrf_token = csrf_match.group(1) if csrf_match else "missing"
            payload = {
                "_csrftoken": csrf_token, "_uid": uid,
                "_uuid": "6f8e51dd-6663-4d93-a5a2-9d9e23126837",
                "device_id": "android-ec0d029217328701",
                "email": (info.get('email') or "").strip(),
                "phone_number": (info.get('phone_number') or "").strip(),
                "username": new_username, "first_name": new_first_name,
                "biography": "", "external_url": "", "chaining_enabled": "on"
            }
            headers = {
                'User-Agent': 'Mozilla/5.0', 'X-CSRFToken': csrf_token,
                'X-IG-App-ID': '936619743392459',
                'Content-Type': 'application/x-www-form-urlencoded', 'Cookie': full_cookie
            }
            try:
                r = requests.post("https://www.instagram.com/api/v1/web/accounts/edit/",
                                  data=payload, headers=headers, timeout=20)
                if not r.text.strip().startswith('{'): return {"status": False, "message": "Server non-JSON"}
                res = r.json()
                if res.get("status") == "ok" or res.get("message") == "feedback_required" or res.get("user"):
                    return {"status": "ok", "message": "Profile updated"}
                return {"status": False, "message": res.get("message", "Unknown error")}
            except Exception as e:
                return {"status": False, "message": str(e)}
        return await asyncio.to_thread(_post)

# ═══════════════════════════════════════════════════════════════════
#  TELEGRAM BOT
# ═══════════════════════════════════════════════════════════════════
client = TelegramClient(SESSION_NAME, API_ID, API_HASH)

async def safe_send(bot, message):
    try:
        await client.send_message(bot, message)
        await asyncio.sleep(2)
    except errors.FloodWaitError as e:
        add_log("warn", f"FloodWait! Sleeping {e.seconds}s")
        await asyncio.sleep(e.seconds)
        await client.send_message(bot, message)

async def click_button(bot, text):
    msgs = await client.get_messages(bot, limit=5)
    for m in msgs:
        if m.buttons:
            for row in m.buttons:
                for btn in row:
                    if text.lower() in btn.text.lower():
                        await m.click(text=btn.text)
                        return True
    return False

async def wait_for_msg(bot, keywords, tries=8, delay=1.5):
    for _ in range(tries):
        msgs = await client.get_messages(bot, limit=3)
        for m in msgs:
            if m.text:
                clean = m.text.replace("`", "").replace("'", "").replace('"', "")
                for kw in keywords:
                    if kw.lower() in clean.lower():
                        return clean
        await asyncio.sleep(delay)
    return None

async def get_new_task_from_bot(bot):
    STATUS["current_action"] = "Searching Task..."
    add_log("info", "Navigating bot...")
    await safe_send(bot, "/start"); await asyncio.sleep(3)
    await safe_send(bot, "📋 Tasks"); await asyncio.sleep(2)

    if not await click_button(bot, "Insta"):
        await safe_send(bot, "🍪 ($0.0350)"); await asyncio.sleep(2)
    if not await click_button(bot, "Create Inst"):
        await safe_send(bot, "🍪 Create Inst($0.0300)"); await asyncio.sleep(3)

    avail_msg = await wait_for_msg(bot, ["Available this hour"], tries=10)
    if not avail_msg: return None

    m_av = re.search(r"Available this hour:\s*(\d+)", avail_msg)
    avail = int(m_av.group(1)) if m_av else -1
    add_log("info", f"Available tasks: {avail}")

    if avail == 0:
        add_log("warn", "Hourly limit reached. Sleeping 10m...")
        STATUS["current_action"] = "Limit Reached"
        await asyncio.sleep(600)
        return "limit_zero"

    STATUS["current_action"] = "Requesting start..."
    if not await click_button(bot, "Start"):
        await safe_send(bot, "▶️ Start"); await asyncio.sleep(2)
        await click_button(bot, "Start")

    STATUS["current_action"] = "Fetching task..."
    task_msg = await wait_for_msg(bot, ["First name", "ogin", "Login"], tries=15)
    if not task_msg: return None

    fn_match = re.search(r"First\s*name\s*:?\s*(.+)", task_msg, re.IGNORECASE)
    lg_match = re.search(r"(?:Login|ogin|Username)\s*:?\s*([A-Za-z0-9._]+)", task_msg, re.IGNORECASE)
    if not fn_match or not lg_match: return None

    first_name = fn_match.group(1).split('\n')[0].strip()
    first_name = re.split(r'\s*(?:Login|ogin)', first_name, flags=re.IGNORECASE)[0].strip()
    login_username = lg_match.group(1).strip()

    if len(first_name) > 30 or len(login_username) > 30:
        add_log("warn", "Invalid task (>30 chars)")
        return "invalid_task"

    add_log("ok", f"Task received: {first_name} | @{login_username}")
    STATUS["current_task"] = f"@{login_username}"
    return {"first_name": first_name, "username": login_username}

async def submit_task_to_bot(bot, cookie_only):
    STATUS["current_action"] = "Submitting..."
    fa_msg = await wait_for_msg(bot, ["2FA key", "2fa", "FA key", "6L5I"], tries=3, delay=1)
    if fa_msg:
        add_log("info", "Sending 2FA...")
        await safe_send(bot, TWO_FA_KEY); await asyncio.sleep(3)
    await safe_send(bot, cookie_only); await asyncio.sleep(3)
    if not await click_button(bot, "Account registered"):
        await safe_send(bot, "✅ Account registered"); await asyncio.sleep(2)
        await click_button(bot, "Account registered")
    add_log("ok", "Task registered!")

async def run_telegram_bot():
    os.system('clear')
    print_banner()
    console.print(Panel(
        Align.center(f"[bold #10B981]◈ AUTO BOT ENGINE STARTING ◈[/]\n[dim]Target:[/] [bold #FBBF24]{TARGET_BOT}[/]"),
        border_style="#10B981", box=DOUBLE, padding=(0, 2)
    ))
    console.print()

    try:
        with console.status("[#60A5FA]Connecting to Telegram...[/]", spinner="dots12"):
            await client.start(phone=PHONE)
        add_log("ok", "Telegram connected.")
        bot = await client.get_entity(TARGET_BOT)
        await asyncio.sleep(1)

        while True:
            if STATUS["ok"] >= 20:
                add_log("warn", "20 tasks done. Cooldown 5 min...")
                STATUS["current_action"] = "Cooldown (20 Tasks)"
                for i in range(300, 0, -1):
                    if i % 60 == 0:
                        add_log("info", f"Cooldown... {i//60}m left")
                    await asyncio.sleep(1)
                STATUS["ok"] = 0
                add_log("ok", "Resuming tasks!")

            cookies = load_cookies()
            if not cookies:
                add_log("warn", "No cookies. Waiting 30s...")
                STATUS["current_action"] = "Waiting for Cookies"
                await asyncio.sleep(30)
                continue

            task = await get_new_task_from_bot(bot)
            if task in ["limit_zero", "invalid_task"] or not task:
                continue

            task_success = False
            for cookie_line in list(cookies):
                add_log("info", f"Trying cookie for @{task['username']}...")
                STATUS["current_action"] = "Processing"

                sid = IG.extract_sessionid(cookie_line)
                if not IG.validate(sid):
                    add_log("err", "Invalid sessionid format.")
                    remove_cookie_line(cookie_line, reason="dead")
                    STATUS["fail"] += 1
                    continue

                # ── LOGIN CHECK ─────────────────────────────────────
                info = await IG.get_info(sid, cookie_line)
                if not info or info.get("status") is False:
                    msg = (info.get("message") or "").lower() if info else "unknown"
                    add_log("err", f"Login failed → login_failed.txt ({msg[:25]})")
                    remove_cookie_line(cookie_line, reason="login_failed")   # ← moves here
                    STATUS["login_fail"] += 1
                    continue

                add_log("ok", f"Logged in: @{info.get('username','')}")
                STATUS["current_action"] = "Changing Profile..."

                res = await IG.change_profile(sid, info, task['username'], task['first_name'], cookie_line)

                if res.get("status") != "ok":
                    err = str(res.get('message', '')).lower()
                    if "username isn't available" in err:
                        add_log("warn", "Username taken!")
                        break
                    elif "14 days" in err:
                        add_log("warn", "Name limit reached.")
                        remove_cookie_line(cookie_line, reason="used")
                        STATUS["fail"] += 1
                        continue
                    else:
                        add_log("err", f"Failed: {err[:40]}")
                        remove_cookie_line(cookie_line, reason="dead")
                        STATUS["fail"] += 1
                        continue

                add_log("ok", "Profile changed!")
                STATUS["current_action"] = "Done"
                await submit_task_to_bot(bot, cookie_line)
                remove_cookie_line(cookie_line, reason="used")
                STATUS["ok"] += 1
                STATUS["current_action"] = "Idle"
                task_success = True
                break

            if not task_success:
                add_log("err", "No cookie matched. Retrying...")
                await asyncio.sleep(5)

    except Exception as e:
        console.print(Panel(f"[bold red]Fatal Error:[/] {e}", border_style="red", box=HEAVY))
        Prompt.ask("[dim]Press Enter to return to menu...[/]")

# ═══════════════════════════════════════════════════════════════════
#  LIVE COOKIE CHECKER
# ═══════════════════════════════════════════════════════════════════
def clean_cookie(raw_line: str) -> str:
    raw_line = raw_line.strip()
    if not raw_line: return ""
    if "datr=" in raw_line: return raw_line[raw_line.find("datr="):]
    elif "sessionid=" in raw_line: return raw_line[raw_line.find("sessionid="):]
    return raw_line

def check_cookie_live(clean_cookie_str: str):
    sid = IG.extract_sessionid(clean_cookie_str)
    if not sid or len(sid) < 10:
        return {"status": False, "message": "Invalid format"}
    bearer = IG.to_bearer(sid)
    headers = {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)',
        'authorization': bearer, 'x-ig-app-id': '936619743392459',
        'Cookie': clean_cookie_str
    }
    try:
        r = requests.get('https://www.instagram.com/api/v1/accounts/edit/web_form_data/',
                         headers=headers, timeout=10)
        if not r.text.strip().startswith('{'): return {"status": False, "message": "Dead (HTML)"}
        data = r.json()
        if not data.get("form_data"): return {"status": False, "message": "Invalid session"}
        return {"status": True, "username": data.get("form_data", {}).get("username", "Unknown")}
    except Exception:
        return {"status": "error", "message": "Timeout/Net"}

def run_live_checker():
    os.system('clear')
    print_banner()
    console.print(Panel(
        Align.center("[bold #10B981]◈ INSTAGRAM 100% LIVE CHECKER ◈[/]\n[dim]Validate cookies in real time[/]"),
        border_style="#10B981", box=DOUBLE, padding=(0, 2)
    ))
    console.print()

    if not COOKIE_FILE.exists():
        console.print(Panel(
            f"[bold red]✘ Cookie file not found:[/] {COOKIE_FILE}",
            border_style="red", box=HEAVY
        ))
        Prompt.ask("[dim]Press Enter to return...[/]")
        return

    with open(COOKIE_FILE, "r", encoding="utf-8", errors="ignore") as f:
        lines = [l.strip() for l in f if l.strip()]

    if not lines:
        console.print(Panel("[bold yellow]⚠ No cookies found in file.[/]", border_style="yellow"))
        Prompt.ask("[dim]Press Enter to return...[/]")
        return

    console.print(f"[bold #FBBF24]◆ Total cookies:[/] [bold white]{len(lines)}[/]\n")

    live_count, dead_count, err_count = 0, 0, 0

    progress = Progress(
        SpinnerColumn(style="#60A5FA"),
        TextColumn("[bold #94A3B8]{task.description}[/]"),
        BarColumn(bar_width=30, style="#334155", complete_style="#10B981"),
        MofNCompleteColumn(),
        TextColumn("[#64748B]•[/]"),
        TimeElapsedColumn(),
        console=console,
    )

    with open(LIVE_OUT, "w", encoding="utf-8") as f_live, open(DEAD_OUT, "w", encoding="utf-8") as f_dead:
        task_id = progress.add_task("Checking cookies...", total=len(lines))
        with progress:
            for raw_line in lines:
                clean_line = clean_cookie(raw_line)
                if not clean_line:
                    progress.advance(task_id)
                    continue

                result = check_cookie_live(clean_line)

                if result.get("status") is True:
                    f_live.write(clean_line + "\n"); f_live.flush()
                    live_count += 1
                    progress.console.print(f"  [bold #10B981]✔ LIVE[/]  [dim]@{result.get('username')}[/]")
                elif result.get("status") is False:
                    f_dead.write(clean_line + "\n"); f_dead.flush()
                    dead_count += 1
                    progress.console.print(f"  [bold #EF4444]✘ DEAD[/]  [dim]{result.get('message')}[/]")
                else:
                    err_count += 1
                    progress.console.print(f"  [bold #F59E0B]⚠ ERR[/]   [dim]{result.get('message')}[/]")

                progress.advance(task_id)
                time.sleep(1.2)

    console.print()
    summary = Table(show_header=False, box=ROUNDED, border_style="#10B981", padding=(0, 2))
    summary.add_column("Label", style="#94A3B8")
    summary.add_column("Value", justify="right")
    summary.add_row("✔ Live Cookies",   f"[bold #10B981]{live_count}[/]")
    summary.add_row("✘ Dead Cookies",   f"[bold #EF4444]{dead_count}[/]")
    summary.add_row("⚠ Errors",         f"[bold #F59E0B]{err_count}[/]")
    summary.add_row("◈ Output Dir",     f"[dim]{OUT_DIR}[/]")

    console.print(Panel(
        Align.center(summary),
        title="[bold #FBBF24]◆ SCAN COMPLETE ◆[/]",
        border_style="#FBBF24", box=DOUBLE, padding=(0, 2)
    ))

    Prompt.ask("\n[dim]Press Enter to return to menu...[/]")

# ═══════════════════════════════════════════════════════════════════
#  MAIN MENU
# ═══════════════════════════════════════════════════════════════════
def main_menu():
    while True:
        os.system('clear')
        print_banner()

        menu = Table(show_header=False, box=box.SIMPLE_HEAD, padding=(0, 2), expand=False)
        menu.add_column("Key", style="#FBBF24", justify="center", width=4)
        menu.add_column("Icon", justify="center", width=3)
        menu.add_column("Description", style="bold white")
        menu.add_column("Tag", style="dim #64748B", justify="right")

        menu.add_row("1", "🤖", "Telegram Auto Bot Push", f"[#A78BFA]{TARGET_BOT}[/]")
        menu.add_row("2", "📸", "Instagram Live Cookie Checker", "[#60A5FA]validator[/]")
        menu.add_row("0", "🚪", "Exit Tool", "[#EF4444]quit[/]")

        console.print(Panel(
            Align.center(menu),
            title="[bold #F472B6]◈ MAIN MENU ◈[/]",
            subtitle="[dim]Select an option below[/]",
            border_style="#F472B6",
            box=DOUBLE,
            padding=(1, 3),
        ))

        # Live file counts
        def _count_file(p):
            if not p.exists(): return 0
            with open(p, "r", encoding="utf-8", errors="ignore") as fh:
                return sum(1 for l in fh if l.strip())

        console.print(
            f"[dim #94A3B8]  ◈ Session:[/] [#10B981]{SESSION_NAME}[/]   "
            f"[dim #94A3B8]◈ Cookies:[/] [#FBBF24]{len(load_cookies())}[/]   "
            f"[dim #94A3B8]◈ Login✘:[/] [#F59E0B]{_count_file(LOGIN_FAILED)}[/]   "
            f"[dim #94A3B8]◈ Version:[/] [#A78BFA]{VERSION}[/]"
        )
        console.print()

        choice = Prompt.ask(
            "[bold #60A5FA]◈ Choose option[/]",
            choices=["0", "1", "2"],
            default="1",
            show_choices=True,
        )

        if choice == "1":
            backup_cookie_file()   # ← backup before running bot
            asyncio.run(run_telegram_bot())
        elif choice == "2":
            run_live_checker()
        elif choice == "0":
            console.print(Panel(
                Align.center("[bold #FBBF24]◈ Shutting down gracefully ◈[/]\n[dim]Goodbye![/]"),
                border_style="#FBBF24", box=DOUBLE, padding=(0, 2)
            ))
            break

# ═══════════════════════════════════════════════════════════════════
if __name__ == "__main__":
    def on_signal(sig, frame):
        console.print("\n[bold red]◈ Terminated by user[/]")
        sys.exit(0)
    _signal.signal(_signal.SIGINT, on_signal)
    _signal.signal(_signal.SIGTERM, on_signal)

    try:
        main_menu()
    except KeyboardInterrupt:
        pass