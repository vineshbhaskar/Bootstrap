from docx import Document
from docx.shared import Pt, RGBColor, Inches, Cm
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_ALIGN_VERTICAL
from docx.oxml.ns import qn
from docx.oxml import OxmlElement
import datetime

doc = Document()

# ── Page margins ────────────────────────────────────────────────────────────
section = doc.sections[0]
section.page_width  = Inches(8.5)
section.page_height = Inches(11)
section.left_margin   = Inches(1.1)
section.right_margin  = Inches(1.1)
section.top_margin    = Inches(1.0)
section.bottom_margin = Inches(1.0)

# ── Helper: set paragraph spacing ──────────────────────────────────────────
def set_spacing(para, before=0, after=6, line=None):
    pf = para.paragraph_format
    pf.space_before = Pt(before)
    pf.space_after  = Pt(after)
    if line:
        pf.line_spacing = Pt(line)

# ── Helper: shade a table cell ─────────────────────────────────────────────
def shade_cell(cell, hex_color):
    tc   = cell._tc
    tcPr = tc.get_or_add_tcPr()
    shd  = OxmlElement('w:shd')
    shd.set(qn('w:val'),   'clear')
    shd.set(qn('w:color'), 'auto')
    shd.set(qn('w:fill'),  hex_color)
    tcPr.append(shd)

# ── Helper: set cell border ─────────────────────────────────────────────────
def set_cell_border(cell, **kwargs):
    tc   = cell._tc
    tcPr = tc.get_or_add_tcPr()
    tcBorders = OxmlElement('w:tcBorders')
    for edge in ('top','left','bottom','right','insideH','insideV'):
        if edge in kwargs:
            tag = OxmlElement(f'w:{edge}')
            for k,v in kwargs[edge].items():
                tag.set(qn(f'w:{k}'), v)
            tcBorders.append(tag)
    tcPr.append(tcBorders)

# ── Colour palette ──────────────────────────────────────────────────────────
DARK_BLUE  = RGBColor(0x1A, 0x3A, 0x5C)
MID_BLUE   = RGBColor(0x2E, 0x6E, 0xB4)
LIGHT_GRAY = RGBColor(0xF2, 0xF4, 0xF7)
MED_GRAY   = RGBColor(0x6B, 0x7A, 0x8D)
BLACK      = RGBColor(0x1A, 0x1A, 0x1A)

STATUS_COLORS = {
    "Implemented":            ("D6EAD6", "1E6B1E"),
    "Implemented differently":("FFF0CC", "7A5200"),
    "Not implemented":        ("FAD9D9", "8B1A1A"),
    "Not applicable":         ("EBEBEB", "4A4A4A"),
}

# ═══════════════════════════════════════════════════════════════════════════
# COVER / HEADER BLOCK
# ═══════════════════════════════════════════════════════════════════════════
h = doc.add_heading('Bootstrap vs. Guide — Implementation Review', level=1)
h.runs[0].font.color.rgb = DARK_BLUE
h.runs[0].font.size      = Pt(22)
h.runs[0].font.bold      = True
set_spacing(h, before=0, after=4)

sub = doc.add_paragraph('Boot-Locked Single-App Device · Compliance Comparison')
sub.runs[0].font.color.rgb = MID_BLUE
sub.runs[0].font.size      = Pt(13)
sub.runs[0].font.bold      = True
set_spacing(sub, before=0, after=2)

meta = doc.add_paragraph(
    f'Prepared by: Vinesh  ·  Date: {datetime.date.today().strftime("%d %B %Y")}  ·  '
    'Reference document: Boot-Locked Single-App Device Guide Rev 1.0'
)
meta.runs[0].font.color.rgb = MED_GRAY
meta.runs[0].font.size      = Pt(10)
set_spacing(meta, before=0, after=10)

# Horizontal rule (1-row, 1-col table as a thin bar)
rule = doc.add_table(rows=1, cols=1)
rule.style = 'Table Grid'
tc = rule.rows[0].cells[0]
shade_cell(tc, '1A3A5C')
tc.paragraphs[0].text = ''
tc.height = Pt(2)
rule.rows[0].height = Pt(4)
doc.add_paragraph().paragraph_format.space_after = Pt(6)

# ═══════════════════════════════════════════════════════════════════════════
# EXECUTIVE SUMMARY
# ═══════════════════════════════════════════════════════════════════════════
s = doc.add_heading('Executive Summary', level=2)
s.runs[0].font.color.rgb = DARK_BLUE
s.runs[0].font.size      = Pt(14)
set_spacing(s, before=6, after=4)

summary_text = (
    "Bootstrap is an Android kiosk launcher built for Samsung Galaxy A06 medical devices running the "
    "BEATX patient application. This document compares Bootstrap's implementation against the "
    "Boot-Locked Single-App Device Guide (Rev 1.0) step-by-step.\n\n"
    "The core finding is that Bootstrap fully implements all three mandatory layers described in the "
    "guide: automatic launch on boot, launcher takeover, and Device Owner with Lock Task enforcement. "
    "All critical security restrictions are in place. The three differences from the guide are "
    "intentional and justified by the medical-device context — specifically, patients require access "
    "to WiFi and Bluetooth quick-settings, which necessitates keeping the status bar accessible. "
    "Two minor enhancements (USB storage restriction and screen-on-while-charging) are identified "
    "as easy additions. The hardware lock layer is not applicable because Bootstrap runs on "
    "standard retail hardware without OEM cooperation."
)
p = doc.add_paragraph(summary_text)
p.runs[0].font.size = Pt(11)
p.runs[0].font.color.rgb = BLACK
set_spacing(p, before=0, after=10)

# ═══════════════════════════════════════════════════════════════════════════
# LEGEND
# ═══════════════════════════════════════════════════════════════════════════
leg_h = doc.add_heading('Status Legend', level=3)
leg_h.runs[0].font.color.rgb = MED_GRAY
leg_h.runs[0].font.size      = Pt(11)
set_spacing(leg_h, before=0, after=4)

legend_items = [
    ("Implemented",             STATUS_COLORS["Implemented"],            "Feature matches the guide exactly."),
    ("Implemented differently", STATUS_COLORS["Implemented differently"],"Feature exists but with a justified deviation."),
    ("Not implemented",         STATUS_COLORS["Not implemented"],        "Feature described in guide is missing."),
    ("Not applicable",          STATUS_COLORS["Not applicable"],         "Requires OEM / custom hardware not available on stock Samsung."),
]

leg_table = doc.add_table(rows=len(legend_items), cols=2)
leg_table.style = 'Table Grid'
leg_table.alignment = WD_TABLE_ALIGNMENT.LEFT

for i, (label, (bg, fg_hex), desc) in enumerate(legend_items):
    c0, c1 = leg_table.rows[i].cells
    shade_cell(c0, bg)
    p0 = c0.paragraphs[0]
    run = p0.add_run(label)
    run.font.size      = Pt(10)
    run.font.bold      = True
    run.font.color.rgb = RGBColor(int(fg_hex[0:2],16), int(fg_hex[2:4],16), int(fg_hex[4:6],16))
    p0.paragraph_format.space_after  = Pt(2)
    p0.paragraph_format.space_before = Pt(2)
    p1 = c1.paragraphs[0]
    run1 = p1.add_run(desc)
    run1.font.size      = Pt(10)
    run1.font.color.rgb = BLACK
    p1.paragraph_format.space_after  = Pt(2)
    p1.paragraph_format.space_before = Pt(2)

# set column widths
leg_table.columns[0].width = Inches(2.2)
leg_table.columns[1].width = Inches(4.0)
doc.add_paragraph().paragraph_format.space_after = Pt(6)

# ═══════════════════════════════════════════════════════════════════════════
# MAIN COMPARISON TABLE
# ═══════════════════════════════════════════════════════════════════════════
t_h = doc.add_heading('Detailed Comparison', level=2)
t_h.runs[0].font.color.rgb = DARK_BLUE
t_h.runs[0].font.size      = Pt(14)
set_spacing(t_h, before=8, after=4)

# Table data: (section_header, [(guide_feature, status_key, notes), ...])
sections = [
    ("Step 01 — Prerequisites", [
        ("API 23+ target device",
         "Implemented",
         "minSdk = 26 (Android 8). Samsung A06 runs Android 14, well above the minimum."),
        ("Clean factory state for Device Owner provisioning",
         "Implemented",
         "Documented in setup_existing_phone.bat and the QR provisioning guide. "
         "Mandatory for dpm set-device-owner — fails if any Google account is present."),
    ]),
    ("Step 02 — App shell", [
        ("Single main activity as the kiosk screen",
         "Implemented",
         "MainActivity.kt is the sole patient-facing screen. AdminActivity and PinActivity "
         "are only accessible to administrators via a PIN and are never shown during kiosk operation."),
    ]),
    ("Step 03 — Auto-start on boot (Layer 1)", [
        ("RECEIVE_BOOT_COMPLETED permission",
         "Implemented",
         "Declared in AndroidManifest.xml."),
        ("Boot receiver launches the app after every reboot",
         "Implemented",
         "BootstrapAdminReceiver handles ACTION_BOOT_COMPLETED, calls applyAll() which "
         "re-enables kiosk policy and starts MainActivity with FLAG_ACTIVITY_NEW_TASK."),
    ]),
    ("Step 04 — Launcher takeover (Layer 2)", [
        ("HOME + DEFAULT + LAUNCHER categories on MainActivity",
         "Implemented",
         "Declared as a static intent filter in the manifest AND enforced dynamically via "
         "addPersistentPreferredActivity() through Device Owner, so the OS cannot present "
         "another launcher picker."),
    ]),
    ("Step 05 — Admin component", [
        ("DeviceAdminReceiver + device_admin.xml policy file",
         "Implemented",
         "BootstrapAdminReceiver extends DeviceAdminReceiver. Registered in AndroidManifest.xml "
         "with the BIND_DEVICE_ADMIN permission and the device_admin.xml meta-data reference."),
    ]),
    ("Step 06 — Grant Device Owner", [
        ("ADB provisioning (development / existing device)",
         "Implemented",
         "setup_existing_phone.bat automates the three ADB commands: install, "
         "dpm set-device-owner, and pm grant WRITE_SECURE_SETTINGS. Double-click to run."),
        ("QR provisioning (production scale)",
         "Implemented",
         "qr_provisioning.html generates the PROVISIONING_DEVICE_ADMIN QR code. "
         "BootstrapAdminReceiver handles the PROFILE_PROVISIONING_COMPLETE broadcast "
         "to enable kiosk automatically after scan."),
        ("Zero-touch enrollment (hundreds of devices)",
         "Not applicable",
         "Intended for enterprise deployments at scale. Current use is a single hospital "
         "ward — ADB or QR setup is sufficient."),
    ]),
    ("Step 07 — Enforce lock (Layer 3)", [
        ("setLockTaskPackages() — whitelist",
         "Implemented",
         "KioskPolicy.kt whitelists Bootstrap plus any admin-configured BEATX packages. "
         "Only whitelisted apps may run while kiosk is active."),
        ("startLockTask() — pin the app",
         "Implemented",
         "Called in MainActivity.onResume() whenever kiosk is enabled, and re-called "
         "after returning from AdminActivity."),
        ("setLockTaskFeatures(0) — fully strip system UI",
         "Implemented differently",
         "Guide recommends passing 0 (full lock). Bootstrap uses "
         "LOCK_TASK_FEATURE_SYSTEM_INFO | LOCK_TASK_FEATURE_HOME | LOCK_TASK_FEATURE_NOTIFICATIONS.\n\n"
         "Justification: (1) Patients require access to WiFi and Bluetooth quick-settings toggles "
         "to connect to hospital networks and peripherals. (2) Samsung Galaxy A06 couples status-bar "
         "visibility to LOCK_TASK_FEATURE_HOME — without it the battery/clock/signal strip disappears. "
         "The Settings app is not whitelisted, so quick-settings cannot be used to escape kiosk."),
    ]),
    ("Step 08 — Harden (block escape routes)", [
        ("DISALLOW_FACTORY_RESET",
         "Implemented",
         "Applied via addUserRestriction() in KioskPolicy.enableKiosk(). Clears on kiosk disable."),
        ("DISALLOW_SAFE_BOOT",
         "Implemented",
         "Applied via addUserRestriction(). Prevents booting into safe mode to bypass kiosk."),
        ("DISALLOW_ADD_USER",
         "Implemented",
         "Applied via addUserRestriction(). Prevents creation of secondary user profiles."),
        ("DISALLOW_MOUNT_PHYSICAL_MEDIA (USB storage)",
         "Not implemented",
         "Not currently in the restrictions list. Low risk — Samsung A06 has no SD card slot "
         "and USB OTG storage access is uncommon on this model. Recommended addition for "
         "completeness and compliance."),
        ("setStatusBarDisabled(admin, true)",
         "Implemented differently",
         "Guide recommends disabling the status bar entirely. Bootstrap keeps it visible "
         "for the same reason as setLockTaskFeatures above — patients need WiFi/BT toggles. "
         "Access to the Settings app from the quick-settings gear is blocked because "
         "Settings is not in the lock-task whitelist."),
        ("setKeyguardDisabled(admin, true) — no lock screen",
         "Implemented",
         "Applied in KioskPolicy.enableKiosk(). The device wakes directly into the kiosk "
         "screen with no swipe, PIN, or face-unlock prompt. Re-enabled when kiosk is disabled."),
        ("STAY_ON_WHILE_PLUGGED_IN = 7 (screen-on while charging)",
         "Not implemented",
         "Guide recommends keeping the screen on while the device is powered. For a docked "
         "medical device this prevents the screen sleeping during patient sessions. "
         "Easy one-line addition to KioskPolicy."),
    ]),
    ("Step 08 — Hardware lock (true unbreakable lock)", [
        ("Locked bootloader",
         "Not applicable",
         "Requires OEM cooperation and a custom OS image. Not possible on stock Samsung A06."),
        ("Android Verified Boot (dm-verity)",
         "Not applicable",
         "Requires a custom system partition. Stock device."),
        ("Recovery and fastboot access removed",
         "Not applicable",
         "Stock device — recovery partition is Samsung standard."),
        ("App baked into signed system image",
         "Not applicable",
         "Bootstrap is installed as a normal APK, not a system app. "
         "System-image baking requires an AOSP build environment and OEM signing keys."),
    ]),
    ("Step 09 — Verify checklist", [
        ("Reboot → app launches automatically, no home screen flash",
         "Implemented",
         "BOOT_COMPLETED fires applyAll() which re-enables Lock Task and starts MainActivity. "
         "addPersistentPreferredActivity() ensures no launcher picker appears."),
        ("Home, back, and recents buttons do nothing",
         "Implemented",
         "Lock Task blocks the recents drawer. Back has no effect inside MainActivity. "
         "Home button returns to MainActivity (the registered kiosk launcher)."),
        ("Status bar cannot be pulled down",
         "Implemented differently",
         "Quick-settings shade is accessible. See setLockTaskFeatures note above."),
        ("Lock screen never appears",
         "Implemented",
         "setKeyguardDisabled(true) removes the lock screen for the duration of kiosk mode."),
        ("No way to reach Settings or any other app",
         "Implemented",
         "Lock-task whitelist contains only Bootstrap and whitelisted BEATX packages. "
         "All other apps, including Settings, are blocked."),
        ("Force crash → app relaunches into lock",
         "Implemented",
         "KioskCommandService is START_STICKY and restarts automatically if killed. "
         "The HOME launcher registration ensures the OS returns to Bootstrap rather than "
         "a raw home screen."),
        ("Factory reset via hardware buttons is refused",
         "Implemented",
         "DISALLOW_FACTORY_RESET and DISALLOW_SAFE_BOOT both applied."),
    ]),
    ("Section 04 — Field and regulated device considerations", [
        ("Signed service unlock path for administrators",
         "Implemented",
         "PIN-protected AdminActivity accessible only through Bootstrap. Includes a "
         "5-consecutive-wrong-attempt lockout (30-second cooldown) to prevent brute-forcing."),
        ("OTA that preserves kiosk policy after updates",
         "Implemented",
         "UpdateCheckReceiver fires every 6 hours via AlarmManager. Updater.checkAndInstall() "
         "downloads and installs the latest APK. BOOT_COMPLETED re-applies kiosk policy on "
         "every restart, so no firmware push can accidentally open the device."),
        ("Defined safe state on crash or reset",
         "Implemented",
         "cancelSafely() always navigates back to MainActivity before finishing. "
         "The HOME launcher registration ensures no raw home screen or blank console is shown."),
        ("Audit logging — boot events, lock state changes, update history",
         "Not implemented",
         "Only Android Logcat (Log.i / Log.w) is used. No persistent log file, no Firebase "
         "audit trail. The guide notes that regulated software lifecycles require this record. "
         "Recommended for production medical deployment."),
        ("Power behaviour — resume into locked app after power loss",
         "Implemented",
         "BOOT_COMPLETED fires after any reboot, including unexpected power cuts. "
         "applyAll() restores kiosk state. Lock screen is disabled so the device comes "
         "up directly in the kiosk."),
    ]),
    ("Additional features beyond the guide scope", [
        ("Remote management via Firebase Firestore",
         "Implemented",
         "KioskCommandService maintains a live Firestore listener. Administrators can "
         "enable/disable kiosk remotely from a web dashboard without touching the device."),
        ("WiFi network picker with signal strength indicators",
         "Implemented",
         "Long-press on the WiFi tile scans available networks, displays signal bars and "
         "a lock icon for secured networks, and allows the patient to connect by entering "
         "a password — all without leaving kiosk mode."),
        ("Bluetooth device picker with live discovery",
         "Implemented",
         "Long-press on the Bluetooth tile shows paired and available devices with live "
         "scan results. Supports pairing new devices via createBond()."),
        ("PIN brute-force protection",
         "Implemented",
         "Five consecutive wrong PIN attempts lock the keypad for 30 seconds with a "
         "countdown message. Prevents rapid automated guessing of the admin PIN."),
    ]),
]

# Build table
col_widths = [Inches(2.0), Inches(1.8), Inches(2.6)]
total_cols = 3

tbl = doc.add_table(rows=1, cols=total_cols)
tbl.style = 'Table Grid'
tbl.alignment = WD_TABLE_ALIGNMENT.LEFT

# Header row
hdr_cells = tbl.rows[0].cells
hdr_labels = ["Guide feature", "Status", "Notes"]
for i, (cell, label) in enumerate(zip(hdr_cells, hdr_labels)):
    shade_cell(cell, '1A3A5C')
    p = cell.paragraphs[0]
    run = p.add_run(label)
    run.font.bold      = True
    run.font.size      = Pt(10)
    run.font.color.rgb = RGBColor(0xFF, 0xFF, 0xFF)
    p.paragraph_format.space_after  = Pt(3)
    p.paragraph_format.space_before = Pt(3)

for section_title, rows in sections:
    # Section header row (merged)
    sec_row = tbl.add_row()
    merged = sec_row.cells[0].merge(sec_row.cells[1]).merge(sec_row.cells[2])
    shade_cell(merged, 'E8ECF2')
    p = merged.paragraphs[0]
    run = p.add_run(section_title)
    run.font.bold      = True
    run.font.size      = Pt(10)
    run.font.color.rgb = DARK_BLUE
    p.paragraph_format.space_after  = Pt(2)
    p.paragraph_format.space_before = Pt(4)

    for feature, status_key, notes in rows:
        bg_hex, fg_hex = STATUS_COLORS[status_key]
        data_row = tbl.add_row()
        c0, c1, c2 = data_row.cells

        # Feature cell
        p0 = c0.paragraphs[0]
        r0 = p0.add_run(feature)
        r0.font.size      = Pt(10)
        r0.font.color.rgb = BLACK
        p0.paragraph_format.space_after  = Pt(3)
        p0.paragraph_format.space_before = Pt(3)

        # Status cell
        shade_cell(c1, bg_hex)
        p1 = c1.paragraphs[0]
        r1 = p1.add_run(status_key)
        r1.font.size      = Pt(9)
        r1.font.bold      = True
        r1.font.color.rgb = RGBColor(int(fg_hex[0:2],16), int(fg_hex[2:4],16), int(fg_hex[4:6],16))
        p1.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p1.paragraph_format.space_after  = Pt(3)
        p1.paragraph_format.space_before = Pt(3)

        # Notes cell
        p2 = c2.paragraphs[0]
        r2 = p2.add_run(notes)
        r2.font.size      = Pt(9.5)
        r2.font.color.rgb = BLACK
        p2.paragraph_format.space_after  = Pt(3)
        p2.paragraph_format.space_before = Pt(3)

# Apply column widths
for row in tbl.rows:
    for i, cell in enumerate(row.cells[:3]):
        cell.width = col_widths[i]

# ═══════════════════════════════════════════════════════════════════════════
# RECOMMENDATIONS SECTION
# ═══════════════════════════════════════════════════════════════════════════
doc.add_paragraph().paragraph_format.space_after = Pt(6)
rec_h = doc.add_heading('Recommendations', level=2)
rec_h.runs[0].font.color.rgb = DARK_BLUE
rec_h.runs[0].font.size      = Pt(14)
set_spacing(rec_h, before=8, after=4)

recs = [
    ("High — add DISALLOW_MOUNT_PHYSICAL_MEDIA",
     "Add one line to KioskPolicy.enableKiosk() to block USB storage access. "
     "Prevents patients from connecting USB drives to the medical device."),
    ("Medium — add STAY_ON_WHILE_PLUGGED_IN",
     "Add dpm.setGlobalSetting(admin, Settings.Global.STAY_ON_WHILE_PLUGGED_IN, \"7\") "
     "so the screen stays on while the device is docked or charging, preventing kiosk "
     "from sleeping mid-session."),
    ("Medium — persistent audit logging",
     "Replace Logcat-only logging with persistent storage (local file or Firebase collection) "
     "for boot events, kiosk enable/disable, PIN attempts, and update installs. "
     "Required for regulated medical device software lifecycles."),
    ("Low — consider zero-touch enrollment if device count grows",
     "If the deployment expands beyond a single ward, register devices for Samsung Knox "
     "zero-touch enrollment so provisioning happens automatically on first power-on with no "
     "manual ADB or QR step."),
]

for i, (title, body) in enumerate(recs, 1):
    p = doc.add_paragraph(style='List Number')
    run_title = p.add_run(f"{title}. ")
    run_title.font.bold      = True
    run_title.font.size      = Pt(11)
    run_title.font.color.rgb = DARK_BLUE
    run_body = p.add_run(body)
    run_body.font.size      = Pt(11)
    run_body.font.color.rgb = BLACK
    set_spacing(p, before=2, after=4)

# ═══════════════════════════════════════════════════════════════════════════
# OVERALL VERDICT
# ═══════════════════════════════════════════════════════════════════════════
doc.add_paragraph().paragraph_format.space_after = Pt(4)
v_h = doc.add_heading('Overall Assessment', level=2)
v_h.runs[0].font.color.rgb = DARK_BLUE
v_h.runs[0].font.size      = Pt(14)
set_spacing(v_h, before=6, after=4)

verdict = (
    "Bootstrap follows the primary Android Device Owner path described in the guide. "
    "All three foundational layers — auto-start, launcher takeover, and Device Owner with "
    "Lock Task enforcement — are correctly implemented and survive device reboots, "
    "app crashes, and power cuts.\n\n"
    "The three deviations from the guide's default settings are justified by the medical "
    "context and the Samsung-specific hardware behaviour. They do not represent security "
    "gaps; the critical restriction (users cannot reach any app outside the whitelist) is "
    "fully maintained.\n\n"
    "Two minor additions (USB storage restriction and screen-on-while-charging) and one "
    "longer-term item (audit logging) are recommended before the application is submitted "
    "for any formal medical software review process."
)
p = doc.add_paragraph(verdict)
p.runs[0].font.size      = Pt(11)
p.runs[0].font.color.rgb = BLACK
set_spacing(p, before=0, after=8)

# ── Footer ───────────────────────────────────────────────────────────────
footer = doc.sections[0].footer
fp = footer.paragraphs[0]
fp.text = (
    f"Bootstrap Implementation Review  ·  "
    f"{datetime.date.today().strftime('%d %B %Y')}  ·  Confidential"
)
fp.runs[0].font.size      = Pt(9)
fp.runs[0].font.color.rgb = MED_GRAY
fp.alignment = WD_ALIGN_PARAGRAPH.CENTER

# ── Save ─────────────────────────────────────────────────────────────────
out_path = r"C:\Users\Praveen\Documents\Vinesh\Transfer files\App lock\Bootstrap app\Bootstrap_Implementation_Review.docx"
doc.save(out_path)
print(f"Saved: {out_path}")
