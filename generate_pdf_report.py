from reportlab.lib.pagesizes import A4
from reportlab.lib.units import cm, mm
from reportlab.lib import colors
from reportlab.lib.styles import getSampleStyleSheet, ParagraphStyle
from reportlab.platypus import (
    SimpleDocTemplate, Paragraph, Spacer, Table, TableStyle,
    HRFlowable, KeepTogether
)
from reportlab.lib.enums import TA_LEFT, TA_CENTER, TA_JUSTIFY
import datetime

OUT = r"C:\Users\Praveen\Documents\Vinesh\Transfer files\App lock\Bootstrap app\Bootstrap_Implementation_Review.pdf"

# ── Colours ─────────────────────────────────────────────────────────────────
C_DARK_BLUE  = colors.HexColor('#1A3A5C')
C_MID_BLUE   = colors.HexColor('#2E6EB4')
C_LIGHT_GRAY = colors.HexColor('#F2F4F7')
C_SECTION_BG = colors.HexColor('#E8ECF2')
C_MED_GRAY   = colors.HexColor('#6B7A8D')
C_BLACK      = colors.HexColor('#1A1A1A')
C_WHITE      = colors.white

STATUS_STYLES = {
    "Implemented":             (colors.HexColor('#D6EAD6'), '#1E6B1E'),
    "Implemented differently": (colors.HexColor('#FFF0CC'), '#7A5200'),
    "Not implemented":         (colors.HexColor('#FAD9D9'), '#8B1A1A'),
    "Not applicable":          (colors.HexColor('#EBEBEB'), '#4A4A4A'),
}

# ── Styles ───────────────────────────────────────────────────────────────────
def build_styles():
    s = {}

    s['title'] = ParagraphStyle('title',
        fontName='Helvetica-Bold', fontSize=22,
        textColor=C_DARK_BLUE, spaceAfter=4, leading=26)

    s['subtitle'] = ParagraphStyle('subtitle',
        fontName='Helvetica-Bold', fontSize=13,
        textColor=C_MID_BLUE, spaceAfter=3, leading=16)

    s['meta'] = ParagraphStyle('meta',
        fontName='Helvetica', fontSize=9,
        textColor=C_MED_GRAY, spaceAfter=10, leading=13)

    s['h2'] = ParagraphStyle('h2',
        fontName='Helvetica-Bold', fontSize=14,
        textColor=C_DARK_BLUE, spaceBefore=14, spaceAfter=5, leading=18)

    s['h3'] = ParagraphStyle('h3',
        fontName='Helvetica-Bold', fontSize=11,
        textColor=C_MED_GRAY, spaceBefore=4, spaceAfter=4, leading=14)

    s['body'] = ParagraphStyle('body',
        fontName='Helvetica', fontSize=10.5,
        textColor=C_BLACK, spaceAfter=6, leading=15, alignment=TA_JUSTIFY)

    s['cell_feature'] = ParagraphStyle('cell_feature',
        fontName='Helvetica', fontSize=9.5,
        textColor=C_BLACK, leading=13, spaceAfter=0)

    s['cell_status'] = ParagraphStyle('cell_status',
        fontName='Helvetica-Bold', fontSize=8.5,
        textColor=C_BLACK, leading=12, alignment=TA_CENTER, spaceAfter=0)

    s['cell_notes'] = ParagraphStyle('cell_notes',
        fontName='Helvetica', fontSize=9,
        textColor=C_BLACK, leading=12.5, spaceAfter=0)

    s['cell_section'] = ParagraphStyle('cell_section',
        fontName='Helvetica-Bold', fontSize=9.5,
        textColor=C_DARK_BLUE, leading=13, spaceAfter=0)

    s['rec_title'] = ParagraphStyle('rec_title',
        fontName='Helvetica-Bold', fontSize=10.5,
        textColor=C_DARK_BLUE, leading=14, spaceAfter=2)

    s['rec_body'] = ParagraphStyle('rec_body',
        fontName='Helvetica', fontSize=10.5,
        textColor=C_BLACK, leading=14, spaceAfter=6, alignment=TA_JUSTIFY)

    s['footer'] = ParagraphStyle('footer',
        fontName='Helvetica', fontSize=8.5,
        textColor=C_MED_GRAY, alignment=TA_CENTER)

    s['legend_label'] = ParagraphStyle('legend_label',
        fontName='Helvetica-Bold', fontSize=9,
        textColor=C_BLACK, leading=12, spaceAfter=0)

    s['legend_desc'] = ParagraphStyle('legend_desc',
        fontName='Helvetica', fontSize=9,
        textColor=C_BLACK, leading=12, spaceAfter=0)

    return s

# ── Footer / Header callback ─────────────────────────────────────────────────
def add_page_decorations(canvas, doc):
    canvas.saveState()
    w, h = A4
    today = datetime.date.today().strftime('%d %B %Y')

    # Top thin bar
    canvas.setFillColor(C_DARK_BLUE)
    canvas.rect(1.5*cm, h - 1.2*cm, w - 3*cm, 2.5*mm, fill=1, stroke=0)

    # Footer line
    canvas.setStrokeColor(C_MED_GRAY)
    canvas.setLineWidth(0.3)
    canvas.line(1.5*cm, 1.6*cm, w - 1.5*cm, 1.6*cm)

    canvas.setFont('Helvetica', 8)
    canvas.setFillColor(C_MED_GRAY)
    canvas.drawString(1.5*cm, 1.1*cm,
        f'Bootstrap Implementation Review  ·  {today}  ·  Confidential')
    canvas.drawRightString(w - 1.5*cm, 1.1*cm, f'Page {doc.page}')

    canvas.restoreState()

# ── Data ─────────────────────────────────────────────────────────────────────
SECTIONS = [
    ("Step 01 — Prerequisites", [
        ("API 23+ target device",
         "Implemented",
         "minSdk = 26 (Android 8). Samsung A06 runs Android 14, well above the minimum."),
        ("Clean factory state for Device Owner provisioning",
         "Implemented",
         "Documented in setup_existing_phone.bat and the QR provisioning guide. "
         "Mandatory — dpm set-device-owner fails if any Google account is present."),
    ]),
    ("Step 02 — App shell", [
        ("Single main activity as the kiosk screen",
         "Implemented",
         "MainActivity.kt is the sole patient-facing screen. AdminActivity and PinActivity "
         "are only accessible to administrators via a PIN, never shown during kiosk operation."),
    ]),
    ("Step 03 — Auto-start on boot (Layer 1)", [
        ("RECEIVE_BOOT_COMPLETED permission",
         "Implemented",
         "Declared in AndroidManifest.xml."),
        ("Boot receiver launches the app on every reboot",
         "Implemented",
         "BootstrapAdminReceiver handles ACTION_BOOT_COMPLETED, calls applyAll() which "
         "re-enables kiosk policy and starts MainActivity with FLAG_ACTIVITY_NEW_TASK."),
    ]),
    ("Step 04 — Launcher takeover (Layer 2)", [
        ("HOME + DEFAULT + LAUNCHER categories on MainActivity",
         "Implemented",
         "Declared as a static intent filter in the manifest AND enforced dynamically via "
         "addPersistentPreferredActivity() through Device Owner, so the OS cannot present "
         "another launcher picker to the user."),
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
         "setup_existing_phone.bat automates all three ADB commands: install, "
         "dpm set-device-owner, and pm grant WRITE_SECURE_SETTINGS. Double-click to run."),
        ("QR provisioning (production scale)",
         "Implemented",
         "qr_provisioning.html generates the PROVISIONING_DEVICE_ADMIN QR code. "
         "BootstrapAdminReceiver handles the PROFILE_PROVISIONING_COMPLETE broadcast "
         "to enable kiosk automatically after scan, with no USB cable needed."),
        ("Zero-touch enrollment (hundreds of devices)",
         "Not applicable",
         "Intended for enterprise deployments at scale. Current use is a single hospital "
         "ward — ADB or QR setup is sufficient at this volume."),
    ]),
    ("Step 07 — Enforce lock (Layer 3)", [
        ("setLockTaskPackages() — lock-task whitelist",
         "Implemented",
         "KioskPolicy.kt whitelists Bootstrap plus any admin-configured BEATX packages. "
         "Only whitelisted apps may run while kiosk is active."),
        ("startLockTask() — pin the app to the screen",
         "Implemented",
         "Called in MainActivity.onResume() whenever kiosk is enabled."),
        ("setLockTaskFeatures(0) — fully strip system UI",
         "Implemented differently",
         "Guide recommends passing 0 (full lock). Bootstrap uses SYSTEM_INFO | HOME | NOTIFICATIONS.\n"
         "Justification: (1) Patients require WiFi and Bluetooth quick-settings to connect to "
         "hospital networks and peripherals. (2) Samsung Galaxy A06 requires LOCK_TASK_FEATURE_HOME "
         "to keep the status bar (battery/clock/signal) visible at all. The Settings app is not "
         "whitelisted so quick-settings cannot be used to escape kiosk."),
    ]),
    ("Step 08 — Harden (block escape routes)", [
        ("DISALLOW_FACTORY_RESET",
         "Implemented",
         "Applied via addUserRestriction() in KioskPolicy.enableKiosk(). Cleared on kiosk disable."),
        ("DISALLOW_SAFE_BOOT",
         "Implemented",
         "Applied via addUserRestriction(). Prevents booting into safe mode to bypass kiosk."),
        ("DISALLOW_ADD_USER",
         "Implemented",
         "Applied via addUserRestriction(). Prevents creation of secondary user profiles."),
        ("DISALLOW_MOUNT_PHYSICAL_MEDIA (USB storage)",
         "Not implemented",
         "Not currently in the restrictions list. Low risk on Samsung A06 (no SD card slot), "
         "but recommended for compliance completeness."),
        ("setStatusBarDisabled(admin, true)",
         "Implemented differently",
         "Guide recommends disabling the status bar entirely. Bootstrap keeps it visible "
         "for the same reason as setLockTaskFeatures — patients need WiFi/BT toggles. "
         "The Settings app remains blocked because it is not in the lock-task whitelist."),
        ("setKeyguardDisabled(admin, true) — disable lock screen",
         "Implemented",
         "Applied in KioskPolicy.enableKiosk(). Device wakes directly into kiosk "
         "with no swipe, PIN, or face-unlock prompt. Re-enabled when kiosk is disabled."),
        ("STAY_ON_WHILE_PLUGGED_IN = 7 (screen-on while charging)",
         "Not implemented",
         "Guide recommends keeping the screen on while powered. For a docked medical device "
         "this prevents the screen sleeping during patient sessions. Easy one-line addition."),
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
         "Bootstrap is installed as a normal APK. System-image baking requires an "
         "AOSP build environment and OEM signing keys."),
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
         "Quick-settings shade is accessible. See setLockTaskFeatures note above for justification."),
        ("Lock screen never appears",
         "Implemented",
         "setKeyguardDisabled(true) removes the lock screen for the duration of kiosk mode."),
        ("No way to reach Settings or any other app",
         "Implemented",
         "Lock-task whitelist contains only Bootstrap and whitelisted BEATX packages. "
         "All other apps, including Settings, are blocked at the OS level."),
        ("Force crash → app relaunches into lock",
         "Implemented",
         "KioskCommandService is START_STICKY. The HOME launcher registration ensures the "
         "OS returns to Bootstrap rather than a raw home screen after a crash."),
        ("Factory reset via hardware buttons is refused",
         "Implemented",
         "DISALLOW_FACTORY_RESET and DISALLOW_SAFE_BOOT both applied via Device Owner."),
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
         "HOME launcher registration ensures no raw home screen is shown on any failure."),
        ("Audit logging — boot events, lock state changes, update history",
         "Not implemented",
         "Only Android Logcat (Log.i / Log.w) is used. No persistent log file, no Firebase "
         "audit trail. Required for regulated medical device software lifecycles."),
        ("Power behaviour — resume into locked app after power loss",
         "Implemented",
         "BOOT_COMPLETED fires after any reboot including unexpected power cuts. "
         "applyAll() restores kiosk state and the lock screen is disabled."),
    ]),
    ("Additional features beyond the guide scope", [
        ("Remote management via Firebase Firestore",
         "Implemented",
         "KioskCommandService maintains a live Firestore listener. Administrators can "
         "enable/disable kiosk remotely from a web dashboard without touching the device."),
        ("WiFi network picker with signal strength indicators",
         "Implemented",
         "Long-press on the WiFi tile scans available networks, displays signal bars and "
         "a lock icon for secured networks, allowing the patient to switch connections "
         "without leaving kiosk mode."),
        ("Bluetooth device picker with live discovery",
         "Implemented",
         "Long-press on the Bluetooth tile shows paired and available devices with live "
         "scan results. Supports pairing new devices via createBond()."),
        ("PIN brute-force protection",
         "Implemented",
         "Five consecutive wrong PIN attempts lock the keypad for 30 seconds. "
         "Prevents rapid automated guessing of the admin PIN."),
    ]),
]

RECOMMENDATIONS = [
    ("High — add DISALLOW_MOUNT_PHYSICAL_MEDIA",
     "Add one line to KioskPolicy.enableKiosk() to block USB storage access. "
     "This prevents patients from connecting USB drives to the medical device "
     "and is a standard hardening step listed in the guide."),
    ("Medium — add STAY_ON_WHILE_PLUGGED_IN",
     "Add dpm.setGlobalSetting(admin, Settings.Global.STAY_ON_WHILE_PLUGGED_IN, \"7\") "
     "to keep the screen on while the device is docked or charging, preventing the "
     "kiosk from sleeping mid-session."),
    ("Medium — persistent audit logging",
     "Replace Logcat-only logging with persistent storage (local file or Firebase collection) "
     "for boot events, kiosk enable/disable actions, PIN attempts, and update installs. "
     "Required for regulated medical device software lifecycles."),
    ("Low — consider zero-touch enrollment if device count grows",
     "If the deployment expands beyond a single ward, register devices for Samsung Knox "
     "zero-touch enrollment so provisioning happens automatically on first power-on with "
     "no manual ADB or QR step needed."),
]

# ── Build document ─────────────────────────────────────────────────────────
def build():
    doc = SimpleDocTemplate(
        OUT,
        pagesize=A4,
        leftMargin=1.8*cm,
        rightMargin=1.8*cm,
        topMargin=2.2*cm,
        bottomMargin=2.4*cm,
    )

    S = build_styles()
    today = datetime.date.today().strftime('%d %B %Y')
    story = []

    # ── Title block ──────────────────────────────────────────────────────
    story.append(Paragraph('Bootstrap vs. Guide — Implementation Review', S['title']))
    story.append(Paragraph('Boot-Locked Single-App Device · Compliance Comparison', S['subtitle']))
    story.append(Paragraph(
        f'Prepared by: Vinesh &nbsp;&nbsp;·&nbsp;&nbsp; Date: {today} &nbsp;&nbsp;·&nbsp;&nbsp; '
        'Reference: Boot-Locked Single-App Device Guide Rev 1.0',
        S['meta']))
    story.append(HRFlowable(width='100%', thickness=2, color=C_DARK_BLUE,
                             spaceAfter=10, spaceBefore=2))

    # ── Executive Summary ────────────────────────────────────────────────
    story.append(Paragraph('Executive Summary', S['h2']))
    story.append(Paragraph(
        'Bootstrap is an Android kiosk launcher built for Samsung Galaxy A06 medical devices '
        'running the BEATX patient application. This document compares Bootstrap\'s implementation '
        'against the Boot-Locked Single-App Device Guide (Rev 1.0) step by step.',
        S['body']))
    story.append(Paragraph(
        'The core finding is that Bootstrap fully implements all three mandatory layers described '
        'in the guide: automatic launch on boot, launcher takeover, and Device Owner with Lock Task '
        'enforcement. All critical security restrictions are in place. The three differences from '
        'the guide are intentional and justified by the medical-device context — specifically, '
        'patients require access to WiFi and Bluetooth quick-settings, which necessitates keeping '
        'the status bar accessible. Two minor enhancements and one longer-term item are identified '
        'as recommended additions before formal medical software review.',
        S['body']))

    # ── Legend ───────────────────────────────────────────────────────────
    story.append(Spacer(1, 4))
    story.append(Paragraph('Status Legend', S['h3']))

    legend_data = [
        [Paragraph('Implemented',             S['legend_label']),
         Paragraph('Feature matches the guide exactly.', S['legend_desc'])],
        [Paragraph('Implemented differently', S['legend_label']),
         Paragraph('Feature exists but with a justified deviation from guide defaults.', S['legend_desc'])],
        [Paragraph('Not implemented',         S['legend_label']),
         Paragraph('Feature described in the guide is absent.', S['legend_desc'])],
        [Paragraph('Not applicable',          S['legend_label']),
         Paragraph('Requires OEM / custom hardware not available on stock Samsung.', S['legend_desc'])],
    ]
    legend_style = TableStyle([
        ('VALIGN',     (0,0), (-1,-1), 'MIDDLE'),
        ('TOPPADDING', (0,0), (-1,-1), 4),
        ('BOTTOMPADDING', (0,0), (-1,-1), 4),
        ('LEFTPADDING',   (0,0), (-1,-1), 8),
        ('RIGHTPADDING',  (0,0), (-1,-1), 8),
        ('GRID',       (0,0), (-1,-1), 0.3, colors.HexColor('#CCCCCC')),
    ])
    for i, k in enumerate(STATUS_STYLES):
        bg, fg_hex = STATUS_STYLES[k]
        legend_style.add('BACKGROUND', (0,i), (0,i), bg)
        legend_style.add('TEXTCOLOR',  (0,i), (0,i), colors.HexColor(fg_hex))

    leg_tbl = Table(legend_data, colWidths=[4.5*cm, 11*cm])
    leg_tbl.setStyle(legend_style)
    story.append(leg_tbl)
    story.append(Spacer(1, 10))

    # ── Comparison table ─────────────────────────────────────────────────
    story.append(Paragraph('Detailed Comparison', S['h2']))

    COL_W = [5.8*cm, 3.8*cm, 7.4*cm]

    # Header row
    tbl_data = [[
        Paragraph('<b><font color="white">Guide feature</font></b>', S['cell_feature']),
        Paragraph('<b><font color="white">Status</font></b>', S['cell_status']),
        Paragraph('<b><font color="white">Notes</font></b>', S['cell_notes']),
    ]]
    row_styles = [
        ('BACKGROUND',    (0,0), (-1,0), C_DARK_BLUE),
        ('TOPPADDING',    (0,0), (-1,0), 5),
        ('BOTTOMPADDING', (0,0), (-1,0), 5),
        ('LEFTPADDING',   (0,0), (-1,-1), 6),
        ('RIGHTPADDING',  (0,0), (-1,-1), 6),
        ('VALIGN',        (0,0), (-1,-1), 'TOP'),
        ('GRID',          (0,0), (-1,-1), 0.3, colors.HexColor('#CCCCCC')),
        ('ALIGN',         (1,0), (1,-1), 'CENTER'),
    ]

    row_idx = 1
    for sec_title, rows in SECTIONS:
        # Section header
        tbl_data.append([
            Paragraph(sec_title, S['cell_section']),
            '', ''
        ])
        row_styles.append(('SPAN',       (0, row_idx), (2, row_idx)))
        row_styles.append(('BACKGROUND', (0, row_idx), (2, row_idx), C_SECTION_BG))
        row_styles.append(('TOPPADDING',    (0, row_idx), (2, row_idx), 5))
        row_styles.append(('BOTTOMPADDING', (0, row_idx), (2, row_idx), 4))
        row_idx += 1

        for feature, status_key, notes in rows:
            bg, fg_hex = STATUS_STYLES[status_key]
            status_para = Paragraph(
                f'<font color="{fg_hex}">{status_key}</font>',
                S['cell_status'])
            tbl_data.append([
                Paragraph(feature, S['cell_feature']),
                status_para,
                Paragraph(notes.replace('\n', '<br/>'), S['cell_notes']),
            ])
            row_styles.append(('BACKGROUND', (1, row_idx), (1, row_idx), bg))
            row_styles.append(('TOPPADDING',    (0, row_idx), (-1, row_idx), 5))
            row_styles.append(('BOTTOMPADDING', (0, row_idx), (-1, row_idx), 5))
            row_idx += 1

    main_tbl = Table(tbl_data, colWidths=COL_W, repeatRows=1)
    main_tbl.setStyle(TableStyle(row_styles))
    story.append(main_tbl)
    story.append(Spacer(1, 14))

    # ── Recommendations ───────────────────────────────────────────────────
    story.append(Paragraph('Recommendations', S['h2']))

    for i, (title, body) in enumerate(RECOMMENDATIONS, 1):
        block = [
            Paragraph(f'{i}.&nbsp;&nbsp;{title}', S['rec_title']),
            Paragraph(body, S['rec_body']),
        ]
        story.append(KeepTogether(block))

    story.append(Spacer(1, 10))

    # ── Overall Assessment ────────────────────────────────────────────────
    story.append(Paragraph('Overall Assessment', S['h2']))
    story.append(Paragraph(
        'Bootstrap follows the primary Android Device Owner path described in the guide. '
        'All three foundational layers — auto-start, launcher takeover, and Device Owner with '
        'Lock Task enforcement — are correctly implemented and survive device reboots, '
        'app crashes, and power cuts.',
        S['body']))
    story.append(Paragraph(
        'The three deviations from the guide\'s default settings are justified by the medical '
        'context and Samsung-specific hardware behaviour. They do not represent security gaps; '
        'the critical restriction (users cannot reach any app outside the whitelist) is '
        'fully maintained.',
        S['body']))
    story.append(Paragraph(
        'Two minor additions (USB storage restriction and screen-on-while-charging) and one '
        'longer-term item (persistent audit logging) are recommended before the application is '
        'submitted for any formal medical software review process.',
        S['body']))

    # ── Build ─────────────────────────────────────────────────────────────
    doc.build(story, onFirstPage=add_page_decorations, onLaterPages=add_page_decorations)
    print(f'Saved: {OUT}')

build()
