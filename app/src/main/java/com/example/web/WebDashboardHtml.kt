package com.example.web

object WebDashboardHtml {

    fun getHtml(): String {
        return """
<!DOCTYPE html>
<html lang="pt-BR">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>WhatsBot Web • Painel de Controle</title>
    <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap" rel="stylesheet">
    <style>
        :root {
            --primary: #58B763;
            --primary-dark: #43A047;
            --primary-light: #E8F5E9;
            --primary-hover: #48a850;
            --bg-page: #F0F2F5;
            --card-bg: #FFFFFF;
            --card-border: #E2E8F0;
            --text-main: #1F2937;
            --text-muted: #64748B;
            --text-green: #2E7D32;
            --accent-blue: #0284c7;
            --danger: #EF4444;
            --danger-light: #FEE2E2;
            --shadow-sm: 0 1px 3px rgba(0,0,0,0.06);
            --shadow-md: 0 4px 12px rgba(0,0,0,0.08);
            --shadow-lg: 0 10px 25px rgba(0,0,0,0.12);
            --sidebar-width: 260px;
            --topbar-height: 64px;
        }

        * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Plus Jakarta Sans', sans-serif; }
        body { background: var(--bg-page); color: var(--text-main); min-height: 100vh; overflow-x: hidden; }

        /* TOPBAR */
        .topbar {
            height: var(--topbar-height);
            background: var(--primary);
            color: #FFFFFF;
            display: flex;
            align-items: center;
            justify-content: space-between;
            padding: 0 20px;
            position: fixed;
            top: 0;
            left: 0;
            right: 0;
            z-index: 1000;
            box-shadow: 0 2px 8px rgba(0,0,0,0.15);
        }

        .topbar-left {
            display: flex;
            align-items: center;
            gap: 16px;
        }

        .menu-toggle-btn {
            background: transparent;
            border: none;
            color: #FFFFFF;
            font-size: 26px;
            cursor: pointer;
            width: 44px;
            height: 44px;
            border-radius: 50%;
            display: flex;
            align-items: center;
            justify-content: center;
            transition: background 0.2s;
        }
        .menu-toggle-btn:hover {
            background: rgba(255, 255, 255, 0.2);
        }

        .topbar-title {
            font-size: 20px;
            font-weight: 700;
            letter-spacing: -0.3px;
        }

        .topbar-right {
            display: flex;
            align-items: center;
            gap: 18px;
        }

        /* TOGGLE SWITCH */
        .automation-toggle-wrapper {
            display: flex;
            align-items: center;
            gap: 10px;
            background: rgba(255, 255, 255, 0.15);
            padding: 6px 14px;
            border-radius: 20px;
        }
        .automation-toggle-label {
            font-size: 13px;
            font-weight: 600;
            color: #FFFFFF;
            user-select: none;
        }
        .switch {
            position: relative;
            display: inline-block;
            width: 46px;
            height: 24px;
        }
        .switch input { opacity: 0; width: 0; height: 0; }
        .slider {
            position: absolute;
            cursor: pointer;
            top: 0; left: 0; right: 0; bottom: 0;
            background-color: rgba(0, 0, 0, 0.25);
            transition: .3s;
            border-radius: 24px;
        }
        .slider:before {
            position: absolute;
            content: "";
            height: 18px;
            width: 18px;
            left: 3px;
            bottom: 3px;
            background-color: white;
            transition: .3s;
            border-radius: 50%;
            box-shadow: 0 2px 4px rgba(0,0,0,0.2);
        }
        input:checked + .slider {
            background-color: #2E7D32;
        }
        input:checked + .slider:before {
            transform: translateX(22px);
        }

        /* SIDEBAR DRAWER */
        .sidebar {
            width: var(--sidebar-width);
            background: #FFFFFF;
            position: fixed;
            top: 0;
            bottom: 0;
            left: 0;
            z-index: 1100;
            box-shadow: var(--shadow-lg);
            transform: translateX(-100%);
            transition: transform 0.3s cubic-bezier(0.4, 0, 0.2, 1);
            display: flex;
            flex-direction: column;
        }
        .sidebar.open {
            transform: translateX(0);
        }

        .sidebar-overlay {
            position: fixed;
            top: 0; left: 0; right: 0; bottom: 0;
            background: rgba(0, 0, 0, 0.45);
            z-index: 1050;
            display: none;
            opacity: 0;
            transition: opacity 0.3s ease;
        }
        .sidebar-overlay.active {
            display: block;
            opacity: 1;
        }

        .sidebar-header {
            height: var(--topbar-height);
            background: var(--primary);
            color: #FFFFFF;
            display: flex;
            align-items: center;
            padding: 0 20px;
            gap: 12px;
            font-size: 18px;
            font-weight: 800;
        }
        .sidebar-header-icon {
            font-size: 24px;
        }

        .sidebar-menu {
            list-style: none;
            padding: 16px 12px;
            flex: 1;
            display: flex;
            flex-direction: column;
            gap: 6px;
        }

        .menu-item-link {
            display: flex;
            align-items: center;
            gap: 14px;
            padding: 12px 18px;
            border-radius: 12px;
            color: var(--text-main);
            text-decoration: none;
            font-size: 15px;
            font-weight: 600;
            transition: all 0.2s;
            cursor: pointer;
        }
        .menu-item-link:hover {
            background: #F8FAFC;
            color: var(--primary-dark);
        }
        .menu-item-link.active {
            background: var(--primary-light);
            color: var(--text-green);
            font-weight: 700;
        }
        .menu-icon {
            font-size: 20px;
            width: 24px;
            text-align: center;
        }

        .sidebar-footer {
            padding: 16px 20px;
            border-top: 1px solid var(--card-border);
            font-size: 12px;
            color: var(--text-muted);
            display: flex;
            justify-content: space-between;
            align-items: center;
        }
        .btn-logout {
            background: transparent;
            border: 1px solid var(--card-border);
            color: var(--danger);
            padding: 6px 12px;
            border-radius: 8px;
            font-size: 12px;
            font-weight: 600;
            cursor: pointer;
        }
        .btn-logout:hover {
            background: var(--danger-light);
        }

        /* MAIN CONTENT AREA */
        .content-container {
            margin-top: var(--topbar-height);
            padding: 24px 20px;
            max-width: 1280px;
            margin-left: auto;
            margin-right: auto;
        }

        /* VIEW CONTAINERS */
        .view-section {
            display: none;
        }
        .view-section.active {
            display: block;
            animation: fadeIn 0.25s ease-out;
        }
        @keyframes fadeIn {
            from { opacity: 0; transform: translateY(6px); }
            to { opacity: 1; transform: translateY(0); }
        }

        /* CARD COMPONENT */
        .card {
            background: var(--card-bg);
            border-radius: 16px;
            border: 1px solid var(--card-border);
            padding: 24px;
            box-shadow: var(--shadow-sm);
            margin-bottom: 24px;
            position: relative;
        }
        .card-header-row {
            display: flex;
            justify-content: space-between;
            align-items: center;
            margin-bottom: 20px;
            padding-bottom: 12px;
            border-bottom: 1px solid #F1F5F9;
            flex-wrap: wrap;
            gap: 10px;
        }
        .card-title {
            font-size: 18px;
            font-weight: 800;
            color: var(--text-main);
            display: flex;
            align-items: center;
            gap: 10px;
        }
        .card-title-badge {
            background: var(--primary-light);
            color: var(--text-green);
            padding: 3px 10px;
            border-radius: 12px;
            font-size: 12px;
            font-weight: 700;
        }

        /* GRIDS */
        .stats-grid-3 {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
            gap: 20px;
            margin-bottom: 24px;
        }
        .stat-card {
            background: var(--card-bg);
            border-radius: 16px;
            border: 1px solid var(--card-border);
            padding: 22px;
            box-shadow: var(--shadow-sm);
        }
        .stat-card-title {
            font-size: 16px;
            font-weight: 800;
            color: var(--text-main);
            margin-bottom: 14px;
            border-bottom: 1px solid #F1F5F9;
            padding-bottom: 8px;
        }
        .stat-line {
            display: flex;
            justify-content: space-between;
            align-items: center;
            font-size: 14px;
            color: var(--text-muted);
            margin-bottom: 8px;
        }
        .stat-value-green {
            font-size: 16px;
            font-weight: 800;
            color: var(--primary-dark);
        }

        .split-grid-2 {
            display: grid;
            grid-template-columns: 1fr;
            gap: 24px;
        }
        @media (min-width: 960px) {
            .split-grid-2 {
                grid-template-columns: 1.05fr 1.15fr;
            }
        }

        /* TABLES */
        .table-responsive {
            width: 100%;
            overflow-x: auto;
        }
        .app-table {
            width: 100%;
            border-collapse: collapse;
            font-size: 14px;
        }
        .app-table th {
            text-align: left;
            padding: 12px 14px;
            background: #F8FAFC;
            color: var(--text-muted);
            font-weight: 700;
            border-bottom: 1px solid var(--card-border);
            font-size: 13px;
        }
        .app-table td {
            padding: 12px 14px;
            border-bottom: 1px solid #F1F5F9;
            color: var(--text-main);
        }
        .app-table tr:hover td {
            background: #FBFDFB;
        }
        .empty-table-msg {
            padding: 24px;
            text-align: center;
            color: var(--text-muted);
            font-size: 14px;
        }

        /* FORMS */
        .form-group {
            margin-bottom: 18px;
        }
        .form-label {
            display: block;
            font-size: 13px;
            font-weight: 700;
            color: var(--text-main);
            margin-bottom: 8px;
        }
        .form-control {
            width: 100%;
            padding: 12px 14px;
            border-radius: 10px;
            border: 1px solid var(--card-border);
            background: #FFFFFF;
            color: var(--text-main);
            font-size: 14px;
            outline: none;
            transition: border-color 0.2s, box-shadow 0.2s;
        }
        .form-control:focus {
            border-color: var(--primary);
            box-shadow: 0 0 0 3px rgba(88, 183, 99, 0.2);
        }
        .form-textarea {
            resize: vertical;
            min-height: 110px;
            line-height: 1.5;
        }

        /* RADIO & CHECKBOX GROUPS */
        .radio-options-row {
            display: flex;
            flex-wrap: wrap;
            gap: 14px;
            margin-top: 6px;
        }
        .radio-option {
            display: flex;
            align-items: center;
            gap: 6px;
            font-size: 13px;
            color: var(--text-main);
            cursor: pointer;
            user-select: none;
        }
        .radio-option input[type="radio"] {
            accent-color: var(--primary);
            width: 16px;
            height: 16px;
            cursor: pointer;
        }
        .checkbox-option {
            display: flex;
            align-items: center;
            gap: 8px;
            font-size: 14px;
            font-weight: 600;
            color: var(--text-main);
            cursor: pointer;
            user-select: none;
        }
        .checkbox-option input[type="checkbox"] {
            accent-color: var(--primary);
            width: 18px;
            height: 18px;
            cursor: pointer;
        }

        /* BUTTONS */
        .btn {
            background: var(--primary);
            color: #FFFFFF;
            border: none;
            padding: 12px 22px;
            border-radius: 10px;
            font-size: 14px;
            font-weight: 700;
            cursor: pointer;
            transition: all 0.2s;
            display: inline-flex;
            align-items: center;
            justify-content: center;
            gap: 8px;
            text-decoration: none;
            user-select: none;
        }
        .btn:hover {
            background: var(--primary-dark);
            transform: translateY(-1px);
            box-shadow: 0 4px 12px rgba(88, 183, 99, 0.3);
        }
        .btn-pill {
            border-radius: 24px;
            padding: 12px 26px;
            box-shadow: var(--shadow-md);
        }
        .btn-outline {
            background: transparent;
            border: 1px solid var(--primary);
            color: var(--primary-dark);
        }
        .btn-outline:hover {
            background: var(--primary-light);
            color: var(--primary-dark);
            box-shadow: none;
        }
        .btn-secondary {
            background: #64748B;
            color: #FFFFFF;
        }
        .btn-secondary:hover {
            background: #475569;
            box-shadow: none;
        }
        .btn-clear {
            background: #F1F5F9;
            color: #475569;
            border: 1px solid var(--card-border);
        }
        .btn-clear:hover {
            background: #E2E8F0;
            color: var(--text-main);
            box-shadow: none;
        }
        .btn-danger-outline {
            background: transparent;
            border: 1px solid var(--danger);
            color: var(--danger);
        }
        .btn-danger-outline:hover {
            background: var(--danger-light);
            box-shadow: none;
        }
        .btn-sm {
            padding: 6px 12px;
            font-size: 12px;
            border-radius: 8px;
        }

        .buttons-row {
            display: flex;
            gap: 12px;
            align-items: center;
            flex-wrap: wrap;
            margin-top: 20px;
        }

        /* LIST ITEMS (Rules & Tags) */
        .item-card {
            background: #FFFFFF;
            border: 1px solid var(--card-border);
            border-radius: 12px;
            padding: 14px 16px;
            margin-bottom: 12px;
            transition: all 0.2s;
            cursor: pointer;
            position: relative;
        }
        .item-card:hover {
            border-color: var(--primary);
            box-shadow: var(--shadow-sm);
        }
        .item-card.selected {
            border-color: var(--primary-dark);
            background: #F7FCF7;
            box-shadow: 0 0 0 2px var(--primary-light);
        }
        .item-header-row {
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            gap: 8px;
        }
        .item-tag-name {
            font-size: 14px;
            font-weight: 700;
            color: var(--primary-dark);
        }
        .item-rule-in {
            font-size: 14px;
            font-weight: 700;
            color: var(--primary-dark);
            margin-bottom: 4px;
        }
        .item-rule-out {
            font-size: 13px;
            color: var(--text-main);
            display: flex;
            align-items: flex-start;
            gap: 6px;
            word-break: break-word;
        }
        .item-msg-snippet {
            font-size: 13px;
            color: var(--text-muted);
            margin-top: 4px;
            word-break: break-word;
            display: -webkit-box;
            -webkit-line-clamp: 2;
            -webkit-box-orient: vertical;
            overflow: hidden;
        }
        .item-actions {
            display: flex;
            gap: 6px;
        }
        .action-icon-btn {
            background: transparent;
            border: none;
            color: var(--text-muted);
            cursor: pointer;
            padding: 4px;
            border-radius: 6px;
            font-size: 16px;
            transition: color 0.2s;
        }
        .action-icon-btn:hover {
            color: var(--primary-dark);
        }
        .action-icon-btn.delete:hover {
            color: var(--danger);
        }

        /* RULE CARD HEADER & BADGES */
        .item-rule-title-row {
            display: flex;
            align-items: center;
            justify-content: space-between;
            gap: 8px;
            margin-bottom: 6px;
        }
        .item-rule-name {
            font-size: 15px;
            font-weight: 800;
            color: var(--text-main);
            word-break: break-word;
        }
        .rule-badge {
            display: inline-flex;
            align-items: center;
            padding: 2px 8px;
            border-radius: 999px;
            font-size: 11px;
            font-weight: 700;
            letter-spacing: 0.3px;
        }
        .rule-badge.active {
            background: rgba(88, 183, 99, 0.15);
            color: var(--primary-dark);
        }
        .rule-badge.paused {
            background: #F1F5F9;
            color: var(--text-muted);
        }
        .rule-badge.type-menu {
            background: #E0F2FE;
            color: #0369A1;
        }
        .rule-badge.type-flow {
            background: #FEF3C7;
            color: #92400E;
        }
        .rule-badge.type-text {
            background: #F3E8FF;
            color: #6B21A8;
        }
        .item-rule-meta-row {
            display: flex;
            flex-wrap: wrap;
            gap: 6px;
            margin-top: 6px;
        }

        /* FORM SECTION DIVIDERS & SUB-CARDS */
        .form-section-title {
            font-size: 13px;
            font-weight: 800;
            text-transform: uppercase;
            letter-spacing: 0.5px;
            color: var(--text-muted);
            margin: 20px 0 10px 0;
            padding-bottom: 6px;
            border-bottom: 1px solid var(--card-border);
            display: flex;
            align-items: center;
            gap: 6px;
        }
        .sub-config-card {
            background: #F8FAFC;
            border: 1px solid var(--card-border);
            border-radius: 10px;
            padding: 14px;
            margin-top: 10px;
        }

        /* VARIABLE TAG CHIPS */
        .tag-chips-box {
            display: flex;
            flex-wrap: wrap;
            gap: 6px;
            margin-top: 8px;
            margin-bottom: 12px;
        }
        .chip-btn {
            background: var(--primary-light);
            border: 1px solid rgba(88, 183, 99, 0.4);
            color: var(--primary-dark);
            padding: 4px 10px;
            border-radius: 6px;
            font-size: 12px;
            font-weight: 700;
            cursor: pointer;
            transition: all 0.15s;
        }
        .chip-btn:hover {
            background: var(--primary);
            color: #FFFFFF;
        }
        .chip-btn.custom-tag {
            background: #E0F2FE;
            border-color: #BAE6FD;
            color: #0369A1;
        }
        .chip-btn.custom-tag:hover {
            background: #0284C7;
            color: #FFFFFF;
        }

        /* MENU BUILDER ACCORDION */
        .menu-builder-card {
            background: #F8FAFC;
            border: 1px solid var(--card-border);
            border-radius: 12px;
            padding: 16px;
            margin-top: 14px;
        }
        .menu-option-row {
            display: grid;
            grid-template-columns: 80px 1fr 1fr auto;
            gap: 8px;
            margin-bottom: 8px;
            align-items: center;
        }

        /* LOGIN OVERLAY */
        .login-overlay {
            position: fixed;
            top: 0; left: 0; right: 0; bottom: 0;
            background: var(--bg-page);
            z-index: 2000;
            display: flex;
            align-items: center;
            justify-content: center;
            padding: 20px;
        }
        .login-card {
            background: #FFFFFF;
            border: 1px solid var(--card-border);
            border-radius: 20px;
            padding: 40px 32px;
            max-width: 440px;
            width: 100%;
            text-align: center;
            box-shadow: var(--shadow-lg);
        }
        .login-logo {
            width: 64px;
            height: 64px;
            background: var(--primary);
            color: #FFFFFF;
            border-radius: 16px;
            display: flex;
            align-items: center;
            justify-content: center;
            font-size: 32px;
            margin: 0 auto 18px;
            box-shadow: 0 4px 14px rgba(88, 183, 99, 0.4);
        }
        .login-title {
            font-size: 22px;
            font-weight: 800;
            color: var(--text-main);
            margin-bottom: 6px;
        }
        .login-subtitle {
            font-size: 13px;
            color: var(--text-muted);
            margin-bottom: 24px;
            line-height: 1.4;
        }
        .pin-field {
            width: 100%;
            font-size: 28px;
            letter-spacing: 8px;
            text-align: center;
            padding: 14px;
            border-radius: 12px;
            border: 2px solid var(--card-border);
            background: #F8FAFC;
            color: var(--text-main);
            margin-bottom: 20px;
            outline: none;
            font-weight: 800;
            transition: all 0.2s;
        }
        .pin-field:focus {
            border-color: var(--primary);
            box-shadow: 0 0 0 4px rgba(88, 183, 99, 0.2);
            background: #FFFFFF;
        }

        /* TOAST NOTIFICATION */
        .toast {
            position: fixed;
            bottom: 24px;
            right: 24px;
            background: #1E293B;
            color: #FFFFFF;
            padding: 12px 20px;
            border-radius: 10px;
            font-size: 14px;
            font-weight: 600;
            box-shadow: var(--shadow-lg);
            z-index: 3000;
            display: none;
            animation: slideUp 0.3s ease;
        }
        .toast.success { background: #15803D; }
        .toast.error { background: #B91C1C; }
        @keyframes slideUp {
            from { transform: translateY(100%); opacity: 0; }
            to { transform: translateY(0); opacity: 1; }
        }

        /* SIMULATOR CHAT */
        .chat-container {
            max-width: 600px;
            margin: 0 auto;
            background: #EFEAE2;
            border-radius: 16px;
            border: 1px solid #D1D7DB;
            overflow: hidden;
            display: flex;
            flex-direction: column;
            height: 520px;
        }
        .chat-messages {
            flex: 1;
            padding: 16px;
            overflow-y: auto;
            display: flex;
            flex-direction: column;
            gap: 10px;
        }
        .chat-bubble {
            max-width: 75%;
            padding: 10px 14px;
            border-radius: 10px;
            font-size: 14px;
            line-height: 1.4;
            box-shadow: 0 1px 2px rgba(0,0,0,0.1);
            position: relative;
            word-break: break-word;
        }
        .chat-bubble.incoming {
            align-self: flex-start;
            background: #FFFFFF;
            border-top-left-radius: 2px;
        }
        .chat-bubble.outgoing {
            align-self: flex-end;
            background: #D9FDD3;
            border-top-right-radius: 2px;
        }
        .chat-input-bar {
            background: #F0F2F5;
            padding: 12px 16px;
            display: flex;
            gap: 10px;
            border-top: 1px solid #E2E8F0;
        }
    </style>
</head>
<body>

    <!-- TOPBAR -->
    <header class="topbar">
        <div class="topbar-left">
            <button class="menu-toggle-btn" id="menuToggleBtn" title="Abrir menu">☰</button>
            <span class="topbar-title" id="screenTitle">Lar</span>
        </div>
        <div class="topbar-right">
            <div id="topbar-battery-badge" class="automation-toggle-wrapper" style="background: rgba(255,255,255,0.2); font-size: 13px; font-weight: 600;" title="Nível da Bateria do Celular">
                <span id="topbar-battery-icon">🔋</span>
                <span id="topbar-battery-text">Bateria: --%</span>
            </div>
            <div class="automation-toggle-wrapper" title="Ligar ou pausar o robô globalmente">
                <span class="automation-toggle-label" id="automationStatusLabel">Robô Ativo</span>
                <label class="switch">
                    <input type="checkbox" id="globalAutomationSwitch" checked onchange="handleToggleAutomation(this.checked)">
                    <span class="slider"></span>
                </label>
            </div>
        </div>
    </header>

    <!-- SIDEBAR DRAWER -->
    <div class="sidebar-overlay" id="sidebarOverlay" onclick="closeSidebar()"></div>
    <aside class="sidebar" id="sidebar">
        <div class="sidebar-header">
            <span class="sidebar-header-icon">🤖</span>
            <span>WhatsBot Web</span>
        </div>
        <ul class="sidebar-menu">
            <li>
                <a class="menu-item-link active" data-target="view-lar" onclick="switchView('view-lar', 'Lar')">
                    <span class="menu-icon">🏠</span>
                    <span>Lar</span>
                </a>
            </li>
            <li>
                <a class="menu-item-link" data-target="view-regras" onclick="switchView('view-regras', 'Regras')">
                    <span class="menu-icon">📋</span>
                    <span>Regras</span>
                </a>
            </li>
            <li>
                <a class="menu-item-link" data-target="view-etiquetas" onclick="switchView('view-etiquetas', 'Etiquetas')">
                    <span class="menu-icon">🏷️</span>
                    <span>Etiquetas</span>
                </a>
            </li>
            <li>
                <a class="menu-item-link" data-target="view-relatorios" onclick="switchView('view-relatorios', 'Relatórios')">
                    <span class="menu-icon">📊</span>
                    <span>Relatórios</span>
                </a>
            </li>
            <li>
                <a class="menu-item-link" data-target="view-simulador" onclick="switchView('view-simulador', 'Simulador')">
                    <span class="menu-icon">💬</span>
                    <span>Simulador</span>
                </a>
            </li>
            <li>
                <a class="menu-item-link" data-target="view-ia" onclick="switchView('view-ia', 'Assistente IA')">
                    <span class="menu-icon">✨</span>
                    <span>Assistente IA</span>
                </a>
            </li>
            <li>
                <a class="menu-item-link" data-target="view-tuya" onclick="switchView('view-tuya', 'Tomada Tuya')">
                    <span class="menu-icon">⚡</span>
                    <span>Tomada Tuya</span>
                </a>
            </li>
        </ul>
        <div class="sidebar-footer">
            <span>WhatsBot v1.0</span>
            <button class="btn-logout" onclick="logoutSession()">Desconectar</button>
        </div>
    </aside>

    <!-- MAIN CONTENT WRAPPER -->
    <main class="content-container">

        <!-- ==================== TELA 1: LAR (HOME / DASHBOARD) ==================== -->
        <section id="view-lar" class="view-section active">
            <!-- 3 TOP STATS CARDS -->
            <div class="stats-grid-3">
                <div class="stat-card">
                    <div class="stat-card-title">Total de mensagens</div>
                    <div class="stat-line">
                        <span>Mensagens recebidas</span>
                        <span class="stat-value-green" id="stat-total-in">0</span>
                    </div>
                    <div class="stat-line">
                        <span>Mensagens de resposta</span>
                        <span class="stat-value-green" id="stat-total-out">0</span>
                    </div>
                </div>

                <div class="stat-card">
                    <div class="stat-card-title">Mensagens individuais</div>
                    <div class="stat-line">
                        <span>Mensagens recebidas</span>
                        <span class="stat-value-green" id="stat-ind-in">0</span>
                    </div>
                    <div class="stat-line">
                        <span>Mensagens de resposta</span>
                        <span class="stat-value-green" id="stat-ind-out">0</span>
                    </div>
                </div>

                <div class="stat-card">
                    <div class="stat-card-title">Mensagens em grupo</div>
                    <div class="stat-line">
                        <span>Mensagens recebidas</span>
                        <span class="stat-value-green" id="stat-grp-in">0</span>
                    </div>
                    <div class="stat-line">
                        <span>Mensagens de resposta</span>
                        <span class="stat-value-green" id="stat-grp-out">0</span>
                    </div>
                </div>
            </div>

            <!-- ATENDIMENTO HUMANO PENDENTE -->
            <div class="card" id="web-handoffs-card" style="display: none; border-color: #F59E0B; background: #FFFBEB;">
                <div class="card-header-row" style="border-bottom-color: #FDE68A;">
                    <div class="card-title" style="color: #92400E;">🙋 Precisam de você (Atendimento Humano)</div>
                    <span class="card-title-badge" id="web-handoffs-count" style="background: #FDE68A; color: #92400E;">0</span>
                </div>
                <div id="web-handoffs-list"></div>
            </div>

            <!-- 2 LIST TABLES -->
            <div class="split-grid-2">
                <!-- LISTA INDIVIDUAL -->
                <div class="card">
                    <div class="card-header-row">
                        <div class="card-title">Lista individual</div>
                    </div>
                    <div class="table-responsive">
                        <table class="app-table">
                            <thead>
                                <tr>
                                    <th>Nome da pessoa</th>
                                    <th style="text-align: right;">Total de recebidas</th>
                                    <th style="text-align: right;">Total de resposta</th>
                                </tr>
                            </thead>
                            <tbody id="table-individuals-body">
                                <tr>
                                    <td colspan="3" class="empty-table-msg">Carregando contatos...</td>
                                </tr>
                            </tbody>
                        </table>
                    </div>
                </div>

                <!-- LISTA DE GRUPOS -->
                <div class="card">
                    <div class="card-header-row">
                        <div class="card-title">Lista de grupos</div>
                    </div>
                    <div class="table-responsive">
                        <table class="app-table">
                            <thead>
                                <tr>
                                    <th>Nome do grupo</th>
                                    <th style="text-align: right;">Total de recebidas</th>
                                    <th style="text-align: right;">Total de resposta</th>
                                </tr>
                            </thead>
                            <tbody id="table-groups-body">
                                <tr>
                                    <td colspan="3" class="empty-table-msg">Carregando grupos...</td>
                                </tr>
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>

            <!-- EXPORT BUTTON -->
            <div style="display: flex; justify-content: flex-end; margin-top: 10px;">
                <button class="btn btn-pill" onclick="exportCsv()">
                    <span>📥</span> EXPORTAR PARA CSV
                </button>
            </div>
        </section>


        <!-- ==================== TELA 2: REGRAS ==================== -->
        <section id="view-regras" class="view-section">
            <div class="split-grid-2">
                <!-- COLUNA ESQUERDA: LISTA DE REGRAS -->
                <div class="card">
                    <div class="card-header-row">
                        <div class="card-title">Regras</div>
                        <button class="btn btn-sm" onclick="clearRuleForm()">+ Nova Regra</button>
                    </div>
                    <div id="rules-list-container">
                        <div class="empty-table-msg">Carregando regras...</div>
                    </div>
                </div>

                <!-- COLUNA DIREITA: FORMULÁRIO DE REGRAS -->
                <div class="card">
                    <div class="card-header-row">
                        <div class="card-title" id="rule-form-title">Criar nova regra</div>
                    </div>

                    <form id="rule-form" onsubmit="handleSaveRule(event)">
                        <input type="hidden" id="rule-id" value="0">

                        <div class="form-group">
                            <label class="checkbox-option">
                                <input type="checkbox" id="rule-enabled" checked>
                                <span>Ativo</span>
                            </label>
                        </div>

                        <div class="form-group">
                            <label class="form-label" for="rule-name">Rótulo da regra</label>
                            <input type="text" id="rule-name" class="form-control" placeholder="Insira o rótulo da regra" required>
                        </div>

                        <div class="form-group">
                            <label class="form-label">Resposta para o aplicativo WA</label>
                            <div class="radio-options-row">
                                <label class="radio-option">
                                    <input type="radio" name="wa_app" value="OFFICIAL" checked>
                                    <span>Oficial de WA</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="wa_app" value="BUSINESS">
                                    <span>WA Negócios</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="wa_app" value="GB">
                                    <span>WA GB</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="wa_app" value="OG">
                                    <span>WA OG</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="wa_app" value="ALL">
                                    <span>Todos</span>
                                </label>
                            </div>
                        </div>

                        <div class="form-group">
                            <label class="form-label" for="rule-pattern">Padrão da mensagem recebida</label>
                            <input type="text" id="rule-pattern" class="form-control" placeholder="Mensagem recebida (ex: olá, info, menu, entrar nw)" required>
                            <div class="radio-options-row" style="margin-top: 10px;">
                                <label class="radio-option">
                                    <input type="radio" name="match_type" value="ALL">
                                    <span>Todos</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="match_type" value="EXACT">
                                    <span>Correspondência exata</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="match_type" value="CONTAINS" checked>
                                    <span>Conter</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="match_type" value="STARTS_WITH">
                                    <span>Começa com</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="match_type" value="ENDS_WITH">
                                    <span>Termina com</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="match_type" value="SIMILARITY">
                                    <span>Similaridade (tolerante a erros)</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="match_type" value="REGEX">
                                    <span>Expressão regular (Regex)</span>
                                </label>
                            </div>
                        </div>

                        <div class="form-group">
                            <label class="form-label">Tipo de Resposta</label>
                            <div class="radio-options-row" style="margin-bottom: 10px;">
                                <label class="radio-option">
                                    <input type="radio" name="response_type" value="TEXT" checked onchange="toggleResponseType('TEXT')">
                                    <span>Texto com Etiquetas</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="response_type" value="MENU" onchange="toggleResponseType('MENU')">
                                    <span>Menu Interativo</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="response_type" value="FLOW" onchange="toggleResponseType('FLOW')">
                                    <span>Fluxo Interativo de Código</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="response_type" value="AI" onchange="toggleResponseType('AI')">
                                    <span>✨ IA (Gemini)</span>
                                </label>
                            </div>

                            <label class="form-label" for="rule-reply">Mensagem de resposta</label>
                            
                            <!-- VARIABLE & TAG CHIPS -->
                            <div style="font-size: 11px; font-weight: 700; color: var(--text-muted); margin-bottom: 4px;">Clique para inserir no cursor:</div>
                            <div class="tag-chips-box" id="variable-chips-container">
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#Primeiro_Nome')">#Primeiro_Nome</button>
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#Nome')">#Nome</button>
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#Sobrenome')">#Sobrenome</button>
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#Data')">#Data</button>
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#Hora')">#Hora</button>
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#Quebra_Linha')">#Quebra_Linha</button>
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#Congregacao_ID')">#Congregacao_ID</button>
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#PIN_Congregacao')">#PIN_Congregacao</button>
                                <button type="button" class="chip-btn" onclick="insertTagIntoReply('#PIN')">#PIN</button>
                            </div>

                            <textarea id="rule-reply" class="form-control form-textarea" placeholder="Digite a mensagem de resposta..."></textarea>
                        </div>

                        <!-- MENU BUILDER (WHEN MENU SELECTED) -->
                        <div id="menu-builder-section" class="menu-builder-card" style="display: none;">
                            <label class="form-label">Opções do Menu Interativo</label>
                            <div id="menu-options-list"></div>
                            <div style="display: flex; gap: 8px; margin-top: 8px; flex-wrap: wrap;">
                                <button type="button" class="btn btn-sm btn-outline" onclick="addMenuOptionRow()">+ Adicionar Opção</button>
                                <button type="button" class="btn btn-sm btn-outline" style="border-color: #0284c7; color: #0284c7;" onclick="addBackOptionRow()">↩️ + Opção "Voltar"</button>
                                <button type="button" class="btn btn-sm btn-outline" style="border-color: #dc2626; color: #dc2626;" onclick="addCancelOptionRow()">❌ + Opção "Cancelar"</button>
                            </div>
                        </div>

                        <!-- SEÇÃO: DESTINATÁRIOS -->
                        <div class="form-section-title">👥 Destinatários</div>
                        <div class="form-group">
                            <label class="form-label">Aplicar regra para</label>
                            <div class="radio-options-row">
                                <label class="radio-option">
                                    <input type="radio" name="recipient_target" value="BOTH" checked onchange="toggleRecipientTarget('BOTH')">
                                    <span>Ambos (Contatos e Grupos)</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="recipient_target" value="INDIVIDUALS" onchange="toggleRecipientTarget('INDIVIDUALS')">
                                    <span>Indivíduos (Contatos)</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="recipient_target" value="GROUPS" onchange="toggleRecipientTarget('GROUPS')">
                                    <span>Grupos</span>
                                </label>
                            </div>
                        </div>

                        <!-- SEÇÃO: CONTATOS ESPECÍFICOS -->
                        <div class="form-section-title">🎯 Contatos Específicos</div>
                        <div class="form-group">
                            <label class="form-label" for="rule-specific-contacts">Responder apenas para estes contatos / números</label>
                            <div class="radio-options-row" style="margin-bottom: 8px;">
                                <label class="radio-option">
                                    <input type="radio" name="specific_match_type" value="CONTAINS" checked>
                                    <span>Conter</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="specific_match_type" value="EXACT">
                                    <span>Exata</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="specific_match_type" value="STARTS_WITH">
                                    <span>Começa com</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="specific_match_type" value="ENDS_WITH">
                                    <span>Termina com</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="specific_match_type" value="REGEX">
                                    <span>Regex</span>
                                </label>
                            </div>
                            <input type="text" id="rule-specific-contacts" class="form-control" placeholder="Separe múltiplos números ou nomes por vírgula">
                            <small style="color: var(--text-muted); font-size: 11px;">Se vazio, responderá para qualquer contato.</small>
                        </div>

                        <!-- SEÇÃO: CONTATOS IGNORADOS -->
                        <div class="form-section-title">🚫 Ignorar Contatos</div>
                        <div class="form-group">
                            <label class="form-label" for="rule-ignored-contacts">Nunca responder para estes contatos / números</label>
                            <div class="radio-options-row" style="margin-bottom: 8px;">
                                <label class="radio-option">
                                    <input type="radio" name="ignored_match_type" value="CONTAINS" checked>
                                    <span>Conter</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="ignored_match_type" value="EXACT">
                                    <span>Exata</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="ignored_match_type" value="STARTS_WITH">
                                    <span>Começa com</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="ignored_match_type" value="ENDS_WITH">
                                    <span>Termina com</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="ignored_match_type" value="REGEX">
                                    <span>Regex</span>
                                </label>
                            </div>
                            <input type="text" id="rule-ignored-contacts" class="form-control" placeholder="Separe múltiplos números ou nomes por vírgula">
                        </div>

                        <!-- SEÇÃO: CONECTAR A UMA PLANILHA -->
                        <div class="form-section-title">📊 Conectar a uma Planilha</div>
                        <div class="form-group">
                            <label class="checkbox-option">
                                <input type="checkbox" id="rule-connect-spreadsheet" onchange="toggleSpreadsheetSection(this.checked)">
                                <span>Conectar a uma planilha do Google Sheets</span>
                            </label>
                            <div id="spreadsheet-config-section" class="sub-config-card" style="display: none;">
                                <div class="form-group">
                                    <label class="form-label" for="rule-spreadsheet-url">Link da Planilha (CSV ou Google Sheets público)</label>
                                    <input type="text" id="rule-spreadsheet-url" class="form-control" placeholder="https://docs.google.com/spreadsheets/d/...">
                                </div>
                                <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px;">
                                    <div class="form-group">
                                        <label class="form-label" for="rule-spreadsheet-id-col">Coluna de Busca (ID / Nome)</label>
                                        <input type="text" id="rule-spreadsheet-id-col" class="form-control" placeholder="Ex: B ou Nome / Sobrenome">
                                    </div>
                                    <div class="form-group">
                                        <label class="form-label" for="rule-spreadsheet-res-col">Colunas de Resultado</label>
                                        <input type="text" id="rule-spreadsheet-res-col" class="form-control" placeholder="Ex: C, B ou PIN, Telefone">
                                    </div>
                                </div>
                            </div>
                        </div>

                        <!-- SEÇÃO: HORÁRIO DE FUNCIONAMENTO (AGENDAMENTO) -->
                        <div class="form-section-title">⏰ Horário de Funcionamento</div>
                        <div class="form-group">
                            <label class="checkbox-option">
                                <input type="checkbox" id="rule-schedule-enabled" onchange="toggleScheduleSection(this.checked)">
                                <span>Ativar horário específico de funcionamento</span>
                            </label>
                            <div id="schedule-config-section" class="sub-config-card" style="display: none;">
                                <div style="display: flex; gap: 14px; align-items: center;">
                                    <div style="flex: 1;">
                                        <label class="form-label" for="rule-schedule-start">Início</label>
                                        <input type="time" id="rule-schedule-start" class="form-control" value="08:00">
                                    </div>
                                    <div style="flex: 1;">
                                        <label class="form-label" for="rule-schedule-end">Término</label>
                                        <input type="time" id="rule-schedule-end" class="form-control" value="18:00">
                                    </div>
                                </div>
                            </div>
                        </div>

                        <!-- SEÇÃO: ATRASO DE RESPOSTA & PRIORIDADE -->
                        <div class="form-section-title">⚙️ Parâmetros de Execução</div>
                        <div class="form-group">
                            <label class="form-label">Atraso de resposta em segundos (Aleatório entre Mín e Máx)</label>
                            <div style="display: flex; gap: 12px;">
                                <input type="number" id="rule-delay-min" class="form-control" value="2" min="0" max="60" placeholder="Mínimo">
                                <input type="number" id="rule-delay-max" class="form-control" value="4" min="0" max="60" placeholder="Máximo">
                            </div>
                        </div>

                        <div class="form-group">
                            <label class="form-label" for="rule-priority">Prioridade da Regra</label>
                            <input type="number" id="rule-priority" class="form-control" value="0" min="0" max="100" placeholder="0 (padrão) - maior número tem maior prioridade">
                        </div>

                        <div class="buttons-row">
                            <button type="submit" class="btn">SALVAR</button>
                            <button type="button" class="btn btn-clear" onclick="clearRuleForm()">CLARO</button>
                        </div>
                    </form>
                </div>
            </div>
        </section>


        <!-- ==================== TELA 3: ETIQUETAS ==================== -->
        <section id="view-etiquetas" class="view-section">
            <div class="split-grid-2">
                <!-- COLUNA ESQUERDA: LISTA DE ETIQUETAS -->
                <div class="card">
                    <div class="card-header-row">
                        <div class="card-title">Etiquetas</div>
                        <button class="btn btn-sm" onclick="clearTagForm()">+ Nova Etiqueta</button>
                    </div>
                    <div id="tags-list-container">
                        <div class="empty-table-msg">Carregando etiquetas...</div>
                    </div>
                </div>

                <!-- COLUNA DIREITA: FORMULÁRIO DE ETIQUETA -->
                <div class="card">
                    <div class="card-header-row">
                        <div class="card-title" id="tag-form-title">Criar nova etiqueta</div>
                    </div>

                    <form id="tag-form" onsubmit="handleSaveTag(event)">
                        <input type="hidden" id="tag-id" value="">

                        <div class="form-group">
                            <label class="form-label" for="tag-name">#Nome da etiqueta (comece com #)</label>
                            <input type="text" id="tag-name" class="form-control" placeholder="#link_da_reuniao" required>
                        </div>

                        <div class="form-group">
                            <label class="form-label" for="tag-message">Digite a mensagem</label>
                            <textarea id="tag-message" class="form-control form-textarea" style="min-height: 140px;" placeholder="Conteúdo da mensagem da etiqueta..." required></textarea>
                        </div>

                        <div class="buttons-row">
                            <button type="submit" class="btn">SALVAR</button>
                            <button type="button" class="btn btn-clear" onclick="clearTagForm()">CLARO</button>
                        </div>
                    </form>
                </div>
            </div>
        </section>


        <!-- ==================== TELA 4: RELATÓRIOS ==================== -->
        <section id="view-relatorios" class="view-section">
            <div class="card">
                <div class="card-header-row">
                    <div class="card-title">Relatórios</div>
                </div>

                <div class="form-group">
                    <label class="form-label">Tipo de mensagem</label>
                    <div class="radio-options-row">
                        <label class="radio-option">
                            <input type="radio" name="report_type" value="INDIVIDUAL" checked>
                            <span>Mensagens individuais</span>
                        </label>
                        <label class="radio-option">
                            <input type="radio" name="report_type" value="GROUP">
                            <span>Mensagens em grupo</span>
                        </label>
                        <label class="radio-option">
                            <input type="radio" name="report_type" value="ALL">
                            <span>Todas as mensagens</span>
                        </label>
                    </div>
                </div>

                <div class="form-group">
                    <label class="form-label">Filtro por data</label>
                    <label class="checkbox-option" style="margin-bottom: 12px;">
                        <input type="checkbox" id="report-date-toggle" onchange="toggleReportDateInputs(this.checked)">
                        <span>Ativar filtro por data</span>
                    </label>
                    <div id="report-date-inputs" style="display: none; gap: 12px; flex-wrap: wrap;">
                        <div style="flex: 1; min-width: 180px;">
                            <span style="font-size: 12px; color: var(--text-muted);">De:</span>
                            <input type="date" id="report-start-date" class="form-control">
                        </div>
                        <div style="flex: 1; min-width: 180px;">
                            <span style="font-size: 12px; color: var(--text-muted);">Até:</span>
                            <input type="date" id="report-end-date" class="form-control">
                        </div>
                    </div>
                </div>

                <div class="buttons-row">
                    <button class="btn" onclick="loadReportData()">
                        <span>🔍</span> VER RELATÓRIO
                    </button>
                    <button class="btn btn-outline" onclick="exportCsv()">
                        <span>📥</span> BAIXAR CSV
                    </button>
                    <button class="btn btn-danger-outline" onclick="resetReportHistory()">
                        <span>🗑️</span> REINICIAR
                    </button>
                </div>
            </div>

            <!-- TABELA DE RESULTADOS DO RELATÓRIO -->
            <div class="card">
                <div class="card-header-row">
                    <div class="card-title">Resultado do Relatório</div>
                    <span id="report-count-badge" class="card-title-badge">0 registros</span>
                </div>
                <div class="table-responsive">
                    <table class="app-table">
                        <thead>
                            <tr>
                                <th>Data/Hora</th>
                                <th>Tipo</th>
                                <th>Remetente / Grupo</th>
                                <th>Direção</th>
                                <th>Mensagem</th>
                            </tr>
                        </thead>
                        <tbody id="table-reports-body">
                            <tr>
                                <td colspan="5" class="empty-table-msg">Clique em "VER RELATÓRIO" para carregar os registros.</td>
                            </tr>
                        </tbody>
                    </table>
                </div>
            </div>
        </section>


        <!-- ==================== TELA 5: SIMULADOR ==================== -->
        <section id="view-simulador" class="view-section">
            <div class="card" style="max-width: 680px; margin: 0 auto;">
                <div class="card-header-row">
                    <div class="card-title">Simulador de WhatsApp</div>
                    <button class="btn btn-sm btn-clear" onclick="clearSimulatorChat()">Limpar Chat</button>
                </div>

                <div class="form-group" style="display: flex; gap: 12px; align-items: center; margin-bottom: 12px;">
                    <input type="text" id="sim-sender-name" class="form-control" value="Carlos Silva" placeholder="Nome do remetente">
                    <label class="checkbox-option" style="white-space: nowrap;">
                        <input type="checkbox" id="sim-is-group">
                        <span>É Grupo</span>
                    </label>
                </div>

                <div class="chat-container">
                    <div class="chat-messages" id="simulator-messages">
                        <div class="chat-bubble incoming">
                            Olá! Digite algo abaixo para testar as respostas automáticas do WhatsBot.
                        </div>
                    </div>
                    <form class="chat-input-bar" onsubmit="handleSendSimulatorMessage(event)">
                        <input type="text" id="sim-input-text" class="form-control" placeholder="Mensagem de teste..." required>
                        <button type="submit" class="btn" style="padding: 0 18px;">Enviar</button>
                    </form>
                </div>
            </div>
        </section>

        <!-- ==================== TELA 6: ASSISTENTE IA (GEMINI) ==================== -->
        <section id="view-ia" class="view-section">
            <div class="split-grid-2">
                <!-- COLUNA ESQUERDA: CONFIGURAÇÕES PRINCIPAIS DA IA -->
                <div class="card">
                    <div class="card-header-row">
                        <div>
                            <div class="card-title">✨ Assistente IA nas Respostas (Gemini)</div>
                            <div style="font-size: 13px; color: var(--text-muted); margin-top: 4px;">
                                A IA responde apenas quando um gatilho configurado for ativado (ou quando você habilitar respostas livres).
                            </div>
                        </div>
                    </div>

                    <form id="ai-settings-form" onsubmit="saveAiSettingsFromWeb(event)">
                        <div class="sub-config-card" style="margin-top: 0; margin-bottom: 16px; display: flex; flex-direction: column; gap: 12px;">
                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 14px;">Ativar IA nas regras com gatilho</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Permite que regras do tipo ✨ IA respondam automaticamente quando o gatilho corresponder.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-triggers-enabled" checked>
                                    <span class="slider"></span>
                                </label>
                            </div>

                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px; border-top: 1px solid var(--card-border); padding-top: 10px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Adaptar respostas de Texto com IA</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Personaliza o texto das regras comuns com IA mantendo dados e links intactos.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-enhance-text-rules">
                                    <span class="slider"></span>
                                </label>
                            </div>

                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px; border-top: 1px solid var(--card-border); padding-top: 10px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Responder também mensagens sem gatilho</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Desativado por padrão: ative apenas se quiser respostas da IA mesmo sem regra correspondente.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-auto-reply-no-match">
                                    <span class="slider"></span>
                                </label>
                            </div>

                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px; border-top: 1px solid var(--card-border); padding-top: 10px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Usar regras ativas como contexto</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Permite que a IA consulte links e informações das suas regras ativas.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-include-rules-context" checked>
                                    <span class="slider"></span>
                                </label>
                            </div>

                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px; border-top: 1px solid var(--card-border); padding-top: 10px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Responder com IA em grupos</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Por padrão responde apenas em conversas individuais.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-reply-in-groups">
                                    <span class="slider"></span>
                                </label>
                            </div>

                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px; border-top: 1px solid var(--card-border); padding-top: 10px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Assinatura discreta de IA</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Adiciona "✨ Resposta assistida por IA" ao final.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-add-signature">
                                    <span class="slider"></span>
                                </label>
                            </div>
                        </div>

                        <!-- TOM DE VOZ -->
                        <div class="form-group">
                            <label class="form-label">Tom de Voz</label>
                            <div class="radio-options-row">
                                <label class="radio-option">
                                    <input type="radio" name="ai_tone" value="FRIENDLY" checked>
                                    <span>Amigável</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="ai_tone" value="PROFESSIONAL">
                                    <span>Profissional</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="ai_tone" value="DIRECT">
                                    <span>Direto</span>
                                </label>
                                <label class="radio-option">
                                    <input type="radio" name="ai_tone" value="FORMAL">
                                    <span>Formal</span>
                                </label>
                            </div>
                        </div>

                        <!-- INSTRUÇÕES / CONTEXTO -->
                        <div class="form-group">
                            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                                <label class="form-label" for="ai-system-prompt" style="margin-bottom: 0;">Instruções / Contexto para a IA</label>
                                <button type="button" class="btn btn-sm btn-clear" onclick="resetAiDefaultPrompt()">Restaurar padrão</button>
                            </div>
                            <textarea id="ai-system-prompt" class="form-control form-textarea" style="min-height: 120px;" placeholder="Descreva como a IA deve responder..."></textarea>
                            <small style="color: var(--text-muted); font-size: 11px;">A IA sempre usa o nome real da pessoa e nunca chama ninguém de "cliente".</small>
                        </div>

                        <!-- IDENTIDADE PERSONALIZÁVEL -->
                        <div class="form-section-title">🪪 Identidade e Nomes Personalizáveis</div>
                        <div class="sub-config-card" style="margin-bottom: 16px;">
                            <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px;">
                                <div class="form-group" style="margin-bottom: 0;">
                                    <label class="form-label" for="ai-assistant-name">Nome da Assistente</label>
                                    <input type="text" id="ai-assistant-name" class="form-control" value="Alice" placeholder="Ex: Alice">
                                </div>
                                <div class="form-group" style="margin-bottom: 0;">
                                    <label class="form-label" for="ai-owner-name">Nome do Responsável</label>
                                    <input type="text" id="ai-owner-name" class="form-control" value="Ton" placeholder="Ex: Ton">
                                </div>
                            </div>
                            <small style="color: var(--text-muted); font-size: 11px; display: block; margin-top: 6px;">
                                Preenchidos automaticamente em #Nome_Assistente e #Nome_Responsavel.
                            </small>
                        </div>

                        <!-- SAUDAÇÃO NO PRIMEIRO CONTATO -->
                        <div class="form-section-title">👋 Saudação no Primeiro Contato</div>
                        <div class="sub-config-card" style="margin-bottom: 16px; display: flex; flex-direction: column; gap: 10px;">
                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Enviar saudação automática</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Apresenta a assistente antes da 1ª resposta da IA em conversas individuais.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-greeting-enabled" checked>
                                    <span class="slider"></span>
                                </label>
                            </div>
                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px; border-top: 1px solid var(--card-border); padding-top: 8px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Apenas no 1º contato / após inatividade</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Não repete a saudação em mensagens consecutivas.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-greeting-first-contact" checked>
                                    <span class="slider"></span>
                                </label>
                            </div>
                            <div class="form-group" style="margin-bottom: 0; border-top: 1px solid var(--card-border); padding-top: 8px;">
                                <label class="form-label" for="ai-greeting-inactivity-hours">Reenviar saudação após (horas sem conversa)</label>
                                <input type="number" id="ai-greeting-inactivity-hours" class="form-control" min="1" max="720" value="24">
                            </div>
                            <div class="form-group" style="margin-bottom: 0;">
                                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                                    <label class="form-label" for="ai-greeting-template" style="margin-bottom: 0;">Texto da saudação</label>
                                    <button type="button" class="btn btn-sm btn-clear" onclick="resetAiDefaultGreeting()">Restaurar padrão</button>
                                </div>
                                <textarea id="ai-greeting-template" class="form-control form-textarea" style="min-height: 86px;"></textarea>
                                <small style="color: var(--text-muted); font-size: 11px;">Variáveis: #Primeiro_Nome, #Nome_Assistente, #Nome_Responsavel</small>
                            </div>
                        </div>

                        <!-- TRANSFERÊNCIA PARA ATENDIMENTO HUMANO -->
                        <div class="form-section-title">🙋 Transferência para Atendimento Humano</div>
                        <div class="sub-config-card" style="margin-bottom: 16px; display: flex; flex-direction: column; gap: 10px;">
                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Transferir quando não souber ou pedirem</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Pausa o bot nesta conversa e avisa o responsável.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-handoff-enabled" checked>
                                    <span class="slider"></span>
                                </label>
                            </div>
                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px; border-top: 1px solid var(--card-border); padding-top: 8px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Notificar no celular ao transferir</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Envia notificação local com o nome e trecho da conversa.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-handoff-notify" checked>
                                    <span class="slider"></span>
                                </label>
                            </div>
                            <div class="form-group" style="margin-bottom: 0; border-top: 1px solid var(--card-border); padding-top: 8px;">
                                <label class="form-label" for="ai-handoff-auto-resume-hours">Retomar bot automaticamente após (horas)</label>
                                <input type="number" id="ai-handoff-auto-resume-hours" class="form-control" min="1" max="720" value="24">
                            </div>
                            <div class="form-group" style="margin-bottom: 0;">
                                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                                    <label class="form-label" for="ai-handoff-message" style="margin-bottom: 0;">Mensagem ao transferir</label>
                                    <button type="button" class="btn btn-sm btn-clear" onclick="resetAiDefaultHandoffMessage()">Restaurar padrão</button>
                                </div>
                                <textarea id="ai-handoff-message" class="form-control form-textarea" style="min-height: 68px;"></textarea>
                            </div>
                            <div class="form-group" style="margin-bottom: 0;">
                                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                                    <label class="form-label" for="ai-handoff-keywords" style="margin-bottom: 0;">Frases de pedido humano (1 por linha)</label>
                                    <button type="button" class="btn btn-sm btn-clear" onclick="resetAiDefaultHandoffKeywords()">Restaurar padrão</button>
                                </div>
                                <textarea id="ai-handoff-keywords" class="form-control form-textarea" style="min-height: 92px;"></textarea>
                            </div>
                        </div>

                        <!-- TRANSCRIÇÃO DE ÁUDIOS -->
                        <div class="form-section-title">🎙️ Transcrição de Áudios e Mensagens de Voz (IA)</div>
                        <div class="sub-config-card" style="margin-bottom: 16px;">
                            <div style="display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 12px;">
                                <div>
                                    <div style="font-weight: 700; font-size: 13px;">Transcrever Áudios Automaticamente</div>
                                    <div style="font-size: 12px; color: var(--text-muted);">Converte áudios recebidos em texto para corresponder gatilhos e responder com IA.</div>
                                </div>
                                <label class="switch">
                                    <input type="checkbox" id="ai-audio-transcription-enabled" checked>
                                    <span class="slider"></span>
                                </label>
                            </div>
                            <div class="form-group" style="margin-bottom: 0;">
                                <label class="form-label" for="ai-audio-transcription-lang">Idioma Principal de Transcrição</label>
                                <input type="text" id="ai-audio-transcription-lang" class="form-control" value="Português (Brasil)" placeholder="Ex: Português (Brasil)">
                            </div>
                        </div>

                        <div class="buttons-row">
                            <button type="submit" class="btn">
                                <span>💾</span> SALVAR CONFIGURAÇÕES DA IA
                            </button>
                        </div>
                    </form>
                </div>

                <!-- COLUNA DIREITA: PLANILHAS COM AS RESPOSTAS PRINCIPAIS + TESTADOR DA IA -->
                <div>
                    <!-- PLANILHAS COM AS RESPOSTAS PRINCIPAIS -->
                    <div class="card">
                        <div class="card-header-row">
                            <div>
                                <div class="card-title">📊 Planilhas com as Respostas Principais</div>
                                <div style="font-size: 12px; color: var(--text-muted); margin-top: 4px;">
                                    Adicione uma ou mais planilhas (Google Sheets público ou CSV) para a IA consultar ao gerar respostas.
                                </div>
                            </div>
                        </div>

                        <div id="ai-spreadsheets-list" style="margin-bottom: 14px;">
                            <div class="empty-table-msg">Nenhuma planilha adicionada ainda.</div>
                        </div>

                        <div class="form-group">
                            <label class="form-label" for="ai-spreadsheet-input">Link da planilha (Google Sheets ou CSV)</label>
                            <textarea id="ai-spreadsheet-input" class="form-control" style="min-height: 68px;" placeholder="https://docs.google.com/spreadsheets/d/..."></textarea>
                            <small style="color: var(--text-muted); font-size: 11px;">
                                Cole um link por vez ou vários (um por linha). No Google Sheets, deixe como "Qualquer pessoa com o link pode ver".
                            </small>
                        </div>

                        <div class="buttons-row" style="margin-top: 10px;">
                            <button type="button" class="btn btn-outline" onclick="addAiSpreadsheetsFromInput()">
                                <span>+</span> ADICIONAR
                            </button>
                            <button type="button" class="btn btn-secondary" id="ai-verify-sheets-btn" onclick="verifyAiSpreadsheetsFromWeb()">
                                <span>🔄</span> VERIFICAR PLANILHAS
                            </button>
                        </div>
                    </div>

                    <!-- TESTAR RESPOSTA DA IA -->
                    <div class="card">
                        <div class="card-header-row">
                            <div>
                                <div class="card-title">🧪 Testar Resposta da IA</div>
                                <div style="font-size: 12px; color: var(--text-muted); margin-top: 4px;">
                                    Simule uma mensagem para ver como a IA Gemini responderá usando o nome da pessoa, suas instruções, regras e planilhas.
                                </div>
                            </div>
                        </div>

                        <div class="form-group">
                            <label class="form-label" for="ai-test-sender">Nome da pessoa (teste)</label>
                            <input type="text" id="ai-test-sender" class="form-control" value="Maria Silva" placeholder="Ex: Maria Silva">
                        </div>

                        <div class="form-group">
                            <label class="form-label" for="ai-test-message">Mensagem simulada da pessoa</label>
                            <textarea id="ai-test-message" class="form-control" style="min-height: 76px;">Olá! Qual o horário da reunião de hoje?</textarea>
                        </div>

                        <button type="button" class="btn" id="ai-run-test-btn" style="width: 100%;" onclick="runAiTestFromWeb()">
                            <span>✨</span> GERAR RESPOSTA DE TESTE
                        </button>

                        <div id="ai-test-result-box" class="sub-config-card" style="display: none; margin-top: 14px;">
                            <div id="ai-test-result-title" style="font-size: 12px; font-weight: 800; color: var(--primary-dark); margin-bottom: 6px;">✨ Resposta da IA:</div>
                            <div id="ai-test-result-text" style="font-size: 14px; line-height: 1.5; white-space: pre-wrap;"></div>
                        </div>
                    </div>
                </div>
            </div>
        </section>

        <!-- ==================== TELA 7: TOMADA TUYA & BATERIA ==================== -->
        <section id="view-tuya" class="view-section">
            <div class="card" style="max-width: 780px; margin: 0 auto;">
                <div class="card-header-row">
                    <div>
                        <div class="card-title">⚡ Tomada Inteligente Tuya & Automação de Bateria</div>
                        <div style="font-size: 13px; color: var(--text-muted); margin-top: 2px;">
                            Liga a tomada inteligente quando a bateria do celular estiver baixa e desliga ao completar.
                        </div>
                    </div>
                </div>

                <!-- STATUS DA BATERIA E TOMADA -->
                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 14px; margin-bottom: 20px;">
                    <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 10px; padding: 14px;">
                        <div style="font-size: 12px; color: #64748B; font-weight: 600;">NÍVEL DE BATERIA</div>
                        <div id="tuya-view-battery" style="font-size: 24px; font-weight: 800; color: #1E293B; margin: 4px 0;">--%</div>
                        <div id="tuya-view-status" style="font-size: 13px; color: #10B981; font-weight: 600;">Desconectado</div>
                    </div>
                    <div style="background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 10px; padding: 14px;">
                        <div style="font-size: 12px; color: #64748B; font-weight: 600;">ÚLTIMA AÇÃO DA TOMADA</div>
                        <div id="tuya-view-last-action" style="font-size: 13px; font-weight: 600; color: #1E293B; margin: 4px 0; min-height: 24px;">Nenhuma ação registrada</div>
                        <div id="tuya-view-last-error" style="font-size: 12px; color: #EF4444; font-weight: 500;"></div>
                    </div>
                </div>

                <form id="tuya-settings-form" onsubmit="saveTuyaSettingsFromWeb(event)">
                    <div class="form-group" style="display: flex; align-items: center; justify-content: space-between; background: #FFFBEB; border: 1px solid #FDE68A; padding: 14px; border-radius: 10px; margin-bottom: 20px;">
                        <div>
                            <div style="font-weight: 700; color: #92400E; font-size: 14px;">Ativar Automação da Tomada</div>
                            <div style="font-size: 12px; color: #B45309;">Monitora a bateria continuamente em segundo plano.</div>
                        </div>
                        <label class="switch">
                            <input type="checkbox" id="tuya-enabled-switch">
                            <span class="slider"></span>
                        </label>
                    </div>

                    <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 14px;">
                        <div class="form-group">
                            <label class="form-label" for="tuya-min-battery">Ligar quando a bateria estiver em ou abaixo de (%):</label>
                            <input type="number" id="tuya-min-battery" class="form-control" min="5" max="95" value="20" required>
                            <small style="color: var(--text-muted); font-size: 11px;">Padrão recomendado: 20%</small>
                        </div>
                        <div class="form-group">
                            <label class="form-label" for="tuya-max-battery">Desligar quando a bateria atingir (%):</label>
                            <input type="number" id="tuya-max-battery" class="form-control" min="10" max="100" value="85" required>
                            <small style="color: var(--text-muted); font-size: 11px;">Padrão recomendado: 80% ou 85%</small>
                        </div>
                    </div>

                    <div style="background: rgba(99, 102, 241, 0.08); border: 1px solid rgba(99, 102, 241, 0.25); border-radius: 10px; padding: 14px; margin-bottom: 16px;">
                        <div style="display: flex; align-items: center; justify-content: space-between;">
                            <div>
                                <div style="font-weight: 700; font-size: 14px; color: var(--primary);">🛡️ Modo Seguro (Backend Proxy)</div>
                                <div style="font-size: 12px; color: var(--text-muted); margin-top: 2px;">
                                    Não guarda o Client Secret no aplicativo/navegador. As chamadas passam pelo seu servidor/Cloud Function.
                                </div>
                            </div>
                            <label class="switch">
                                <input type="checkbox" id="tuya-use-backend-proxy" onchange="toggleTuyaSecurityFields()">
                                <span class="slider"></span>
                            </label>
                        </div>
                    </div>

                    <!-- Campos do Modo Seguro -->
                    <div id="tuya-backend-fields" style="display: none;">
                        <div class="form-group">
                            <label class="form-label" for="tuya-backend-url">URL do Backend Seguro / Cloud Function</label>
                            <input type="text" id="tuya-backend-url" class="form-control" placeholder="https://us-central1-meu-projeto.cloudfunctions.net/tuyaPowerToggle">
                            <small style="color: var(--text-muted); font-size: 11px;">Endpoint HTTPS do seu servidor seguro que guarda o Client Secret da Tuya.</small>
                        </div>
                        <div class="form-group">
                            <label class="form-label" for="tuya-backend-auth-token">Token de Autorização (Opcional)</label>
                            <input type="password" id="tuya-backend-auth-token" class="form-control" placeholder="Bearer token ou API Key">
                            <small style="color: var(--text-muted); font-size: 11px;">Enviado no cabeçalho Authorization para proteger o endpoint da sua Cloud Function.</small>
                        </div>
                    </div>

                    <!-- Campos do Modo Direto -->
                    <div id="tuya-direct-fields">
                        <div class="form-group">
                            <label class="form-label" for="tuya-client-id">Access ID / Client ID (Tuya Cloud)</label>
                            <input type="text" id="tuya-client-id" class="form-control" placeholder="Ex: tuya_client_id_...">
                        </div>

                        <div class="form-group">
                            <label class="form-label" for="tuya-client-secret">Access Secret (Tuya Cloud)</label>
                            <input type="password" id="tuya-client-secret" class="form-control" placeholder="Deixe em branco para manter a chave atual">
                        </div>
                    </div>

                    <div class="form-group">
                        <label class="form-label" for="tuya-device-id">Device ID da Tomada Inteligente</label>
                        <input type="text" id="tuya-device-id" class="form-control" placeholder="Ex: eb12345678abcdef..." required>
                        <small style="color: var(--text-muted); font-size: 11px;">Obtenha no painel Tuya IoT ou nos detalhes do dispositivo no app Smart Life / Tuya Smart.</small>
                    </div>

                    <div class="form-group">
                        <label class="form-label" for="tuya-region">Data Center da Região (us, eu, cn, in)</label>
                        <input type="text" id="tuya-region" class="form-control" value="us" required>
                        <small style="color: var(--text-muted); font-size: 11px;">Para América Latina e Brasil utilize: <b>us</b></small>
                    </div>

                    <div class="buttons-row" style="margin-top: 20px;">
                        <button type="submit" class="btn">
                            <span>💾</span> SALVAR CONFIGURAÇÕES
                        </button>
                        <button type="button" class="btn btn-outline" onclick="triggerTuyaPowerWeb(true)">
                            <span>⚡</span> LIGAR TOMADA AGORA
                        </button>
                        <button type="button" class="btn btn-danger-outline" onclick="triggerTuyaPowerWeb(false)">
                            <span>🛑</span> DESLIGAR TOMADA AGORA
                        </button>
                    </div>
                </form>
            </div>
        </section>

    </main>

    <!-- LOGIN MODAL / CARD OVERLAY -->
    <div class="login-overlay" id="loginOverlay">
        <div class="login-card">
            <div class="login-logo">🤖</div>
            <h2 class="login-title">WhatsBot Web</h2>
            <p class="login-subtitle">Digite o código de 6 dígitos gerado na tela "WhatsBot Web" do aplicativo no seu celular:</p>
            <input type="text" id="pinInput" class="pin-field" maxlength="6" placeholder="000000" autofocus>
            <button class="btn" style="width: 100%;" onclick="submitPinLogin()">CONECTAR</button>
        </div>
    </div>

    <!-- TOAST NOTIFICATION -->
    <div class="toast" id="toastBox">Mensagem</div>

    <!-- MAIN DASHBOARD LOGIC SCRIPT -->
    <script>
        let authToken = localStorage.getItem('whatsbot_web_token') || '';
        let rulesCache = [];
        let tagsCache = [];
        let menuOptionsCache = [];

        // SIDEBAR TOGGLE
        const sidebar = document.getElementById('sidebar');
        const sidebarOverlay = document.getElementById('sidebarOverlay');
        const menuToggleBtn = document.getElementById('menuToggleBtn');

        menuToggleBtn.addEventListener('click', () => {
            sidebar.classList.toggle('open');
            sidebarOverlay.classList.toggle('active');
        });

        function closeSidebar() {
            sidebar.classList.remove('open');
            sidebarOverlay.classList.remove('active');
        }

        // VIEW SWITCHER
        function switchView(viewId, title) {
            document.querySelectorAll('.view-section').forEach(sec => sec.classList.remove('active'));
            document.querySelectorAll('.menu-item-link').forEach(link => link.classList.remove('active'));

            const targetSection = document.getElementById(viewId);
            if (targetSection) targetSection.classList.add('active');

            const activeLink = document.querySelector(`.menu-item-link[data-target="${'$'}{viewId}"]`);
            if (activeLink) activeLink.classList.add('active');

            document.getElementById('screenTitle').innerText = title;
            closeSidebar();

            if (viewId === 'view-lar') loadDashboardStats();
            if (viewId === 'view-regras') loadRules();
            if (viewId === 'view-etiquetas') loadTags();
            if (viewId === 'view-relatorios') loadReportData();
            if (viewId === 'view-ia') loadAiSettings();
            if (viewId === 'view-tuya') loadTuyaSettings();
        }

        // TOAST
        function showToast(msg, isSuccess = true) {
            const toast = document.getElementById('toastBox');
            toast.innerText = msg;
            toast.className = 'toast ' + (isSuccess ? 'success' : 'error');
            toast.style.display = 'block';
            setTimeout(() => { toast.style.display = 'none'; }, 3200);
        }

        // AUTHENTICATION & LOGIN
        async function checkAuthStatus() {
            if (!authToken) {
                document.getElementById('loginOverlay').style.display = 'flex';
                return;
            }
            try {
                const res = await fetch('/api/status', {
                    headers: { 'X-Auth-Token': authToken }
                });
                const data = await res.json();
                if (data.authenticated) {
                    document.getElementById('loginOverlay').style.display = 'none';
                    document.getElementById('globalAutomationSwitch').checked = !!data.automationEnabled;
                    updateAutomationLabel(!!data.automationEnabled);

                    if (data.batteryLevel !== undefined && data.batteryLevel >= 0) {
                        const icon = data.batteryCharging ? '⚡' : '🔋';
                        const chargingTxt = data.batteryCharging ? ' (Carregando)' : '';
                        document.getElementById('topbar-battery-text').innerText = 'Bateria: ' + data.batteryLevel + '%' + chargingTxt;
                        document.getElementById('topbar-battery-icon').innerText = icon;
                    }

                    loadDashboardStats();
                    loadTags();
                } else {
                    document.getElementById('loginOverlay').style.display = 'flex';
                }
            } catch (e) {
                document.getElementById('loginOverlay').style.display = 'flex';
            }
        }

        async function submitPinLogin() {
            const pin = document.getElementById('pinInput').value.trim();
            if (pin.length < 6) {
                showToast('Digite o código de 6 dígitos completo', false);
                return;
            }
            try {
                const res = await fetch('/api/login', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ code: pin })
                });
                const data = await res.json();
                if (data.success && data.token) {
                    authToken = data.token;
                    localStorage.setItem('whatsbot_web_token', authToken);
                    document.getElementById('loginOverlay').style.display = 'none';
                    showToast('Conectado com sucesso!');
                    checkAuthStatus();
                } else {
                    showToast(data.error || 'Código incorreto', false);
                }
            } catch (e) {
                showToast('Falha na comunicação com o servidor', false);
            }
        }

        function logoutSession() {
            authToken = '';
            localStorage.removeItem('whatsbot_web_token');
            document.getElementById('loginOverlay').style.display = 'flex';
            closeSidebar();
        }

        // AUTOMATION GLOBAL TOGGLE
        function updateAutomationLabel(isEnabled) {
            const lbl = document.getElementById('automationStatusLabel');
            lbl.innerText = isEnabled ? 'Robô Ativo' : 'Robô Pausado';
        }

        async function handleToggleAutomation(checked) {
            updateAutomationLabel(checked);
            try {
                const res = await fetch('/api/automation/toggle', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({ enabled: checked })
                });
                const data = await res.json();
                if (data.success) {
                    showToast(checked ? 'Automação ativada!' : 'Automação pausada');
                }
            } catch (e) {
                showToast('Erro ao alterar status', false);
            }
        }

        // TELA 1: LAR STATS
        async function loadDashboardStats() {
            try {
                const res = await fetch('/api/stats', {
                    headers: { 'X-Auth-Token': authToken }
                });
                if (!res.ok) return;
                const data = await res.json();

                // Counters
                document.getElementById('stat-total-in').innerText = data.total ? data.total.incoming : 0;
                document.getElementById('stat-total-out').innerText = data.total ? data.total.outgoing : 0;
                document.getElementById('stat-ind-in').innerText = data.individuals ? data.individuals.incoming : 0;
                document.getElementById('stat-ind-out').innerText = data.individuals ? data.individuals.outgoing : 0;
                document.getElementById('stat-grp-in').innerText = data.groups ? data.groups.incoming : 0;
                document.getElementById('stat-grp-out').innerText = data.groups ? data.groups.outgoing : 0;

                // Individual Table
                const indTbody = document.getElementById('table-individuals-body');
                if (data.individualsList && data.individualsList.length > 0) {
                    indTbody.innerHTML = data.individualsList.map(item => `
                        <tr>
                            <td><strong>${'$'}{escapeHtml(item.name)}</strong></td>
                            <td style="text-align: right; color: var(--primary-dark); font-weight: 700;">${'$'}{item.incoming}</td>
                            <td style="text-align: right; color: var(--primary-dark); font-weight: 700;">${'$'}{item.outgoing}</td>
                        </tr>
                    `).join('');
                } else {
                    indTbody.innerHTML = '<tr><td colspan="3" class="empty-table-msg">Nenhuma mensagem individual registrada ainda.</td></tr>';
                }

                // Groups Table
                const grpTbody = document.getElementById('table-groups-body');
                if (data.groupsList && data.groupsList.length > 0) {
                    grpTbody.innerHTML = data.groupsList.map(item => `
                        <tr>
                            <td><strong>${'$'}{escapeHtml(item.name)}</strong></td>
                            <td style="text-align: right; color: var(--primary-dark); font-weight: 700;">${'$'}{item.incoming}</td>
                            <td style="text-align: right; color: var(--primary-dark); font-weight: 700;">${'$'}{item.outgoing}</td>
                        </tr>
                    `).join('');
                } else {
                    grpTbody.innerHTML = '<tr><td colspan="3" class="empty-table-msg">Nenhuma mensagem em grupo registrada ainda.</td></tr>';
                }

                loadHandoffsWeb();
            } catch (e) {
                console.error('Erro ao carregar estatísticas:', e);
            }
        }

        async function loadHandoffsWeb() {
            const card = document.getElementById('web-handoffs-card');
            const listEl = document.getElementById('web-handoffs-list');
            const countEl = document.getElementById('web-handoffs-count');
            if (!card || !listEl || !countEl) return;
            try {
                const res = await fetch('/api/handoffs', {
                    headers: { 'X-Auth-Token': authToken }
                });
                if (!res.ok) return;
                const items = await res.json();
                if (!Array.isArray(items) || items.length === 0) {
                    card.style.display = 'none';
                    listEl.innerHTML = '';
                    return;
                }
                card.style.display = 'block';
                countEl.textContent = items.length + (items.length === 1 ? ' conversa' : ' conversas');
                listEl.innerHTML = items.map(h => `
                    <div class="item-card" style="background: #FFFFFF; border-color: #FDE68A; margin-bottom: 10px;">
                        <div class="item-header-row">
                            <div>
                                <div style="font-weight: 800; font-size: 14px; color: #1F2937;">${'$'}{escapeHtml(h.displayName)}</div>
                                <div style="font-size: 11px; color: #92400E; font-weight: 700; margin-top: 2px;">${'$'}{escapeHtml(h.reasonLabel || '')} • ${'$'}{escapeHtml(h.timeFormatted || '')}</div>
                                <div style="font-size: 13px; color: #4B5563; margin-top: 4px;">"${'$'}{escapeHtml(h.lastMessageSnippet || '')}"</div>
                            </div>
                            <button type="button" class="btn btn-sm" style="background: #D97706;" onclick="resumeHandoffFromWeb('${'$'}{escapeHtml(h.contactIdentifier).replace(/'/g, "\\'")}')">
                                ▶ Retomar bot
                            </button>
                        </div>
                    </div>
                `).join('');
            } catch (e) {
                console.error('Erro ao carregar atendimentos pendentes:', e);
            }
        }

        async function resumeHandoffFromWeb(contactIdentifier) {
            try {
                const res = await fetch('/api/handoffs/resume', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({ contactIdentifier: contactIdentifier })
                });
                const data = await res.json();
                if (data.success) {
                    showToast('Bot retomado para ' + contactIdentifier + '!');
                    loadHandoffsWeb();
                } else {
                    showToast(data.error || 'Não foi possível retomar o bot', false);
                }
            } catch (e) {
                showToast('Falha ao retomar bot', false);
            }
        }

        // TELA 2: REGRAS
        async function loadRules() {
            try {
                const res = await fetch('/api/rules', {
                    headers: { 'X-Auth-Token': authToken }
                });
                if (!res.ok) return;
                rulesCache = await res.json();
                renderRulesList();
            } catch (e) {
                console.error(e);
            }
        }

        function renderRulesList() {
            const container = document.getElementById('rules-list-container');
            if (!rulesCache || rulesCache.length === 0) {
                container.innerHTML = '<div class="empty-table-msg">Nenhuma regra cadastrada. Crie uma ao lado!</div>';
                return;
            }

            container.innerHTML = rulesCache.map(r => {
                const ruleTitle = (r.name && r.name.trim().length > 0) ? r.name : ('Regra #' + r.id);
                const patText = (r.patterns && r.patterns.length > 0) ? r.patterns.join(', ') : 'Qualquer mensagem';
                const isFlow = (r.responseType && r.responseType.toUpperCase() === 'FLOW') || (r.name && r.name.toLowerCase().indexOf('entrar nw') !== -1);
                const isMenu = r.responseType === 'MENU';
                const isAi = r.responseType && r.responseType.toUpperCase() === 'AI';

                let replySnippet = r.responseText || '🤖 [Resposta Automática]';
                if (isMenu) replySnippet = '📋 [Menu Interativo]';
                else if (isFlow) replySnippet = '⚡ [Fluxo Interativo de Código]';
                else if (isAi) replySnippet = r.responseText ? ('✨ ' + r.responseText) : '✨ [Resposta gerada por IA Gemini]';

                const activeId = document.getElementById('rule-id').value;
                const isSelected = activeId == r.id;

                let typeBadge = '<span class="rule-badge type-text">Texto</span>';
                if (isMenu) typeBadge = '<span class="rule-badge type-menu">Menu</span>';
                else if (isFlow) typeBadge = '<span class="rule-badge type-flow">Fluxo</span>';
                else if (isAi) typeBadge = '<span class="rule-badge" style="background: #EEF2FF; color: #4338CA;">✨ IA</span>';

                const statusBadge = r.enabled
                    ? '<span class="rule-badge active">Ativo</span>'
                    : '<span class="rule-badge paused">Pausado</span>';

                let spreadsheetBadge = '';
                if (r.connectToSpreadsheet) {
                    spreadsheetBadge = '<span class="rule-badge" style="background: #ECFDF5; color: #047857;">📊 Planilha</span>';
                }

                let scheduleBadge = '';
                if (r.scheduleEnabled && r.startTime && r.endTime) {
                    scheduleBadge = `<span class="rule-badge" style="background: #FEF3C7; color: #B45309;">⏰ ${'$'}{r.startTime}-${'$'}{r.endTime}</span>`;
                }

                let targetBadge = '';
                if (r.recipientTarget === 'GROUPS' || r.recipientTarget === 'GROUPS_ONLY') {
                    targetBadge = '<span class="rule-badge" style="background: #EDE9FE; color: #6D28D9;">Grupos</span>';
                } else if (r.recipientTarget === 'INDIVIDUALS' || r.recipientTarget === 'CONTACTS_ONLY') {
                    targetBadge = '<span class="rule-badge" style="background: #E0E7FF; color: #4338CA;">Contatos</span>';
                }

                return `
                    <div class="item-card ${'$'}{isSelected ? 'selected' : ''}" onclick="populateRuleForm(${'$'}{r.id})">
                        <div class="item-rule-title-row">
                            <div class="item-rule-name">${'$'}{escapeHtml(ruleTitle)}</div>
                            <div class="item-actions" onclick="event.stopPropagation()">
                                <button class="action-icon-btn" title="${'$'}{r.enabled ? 'Pausar' : 'Ativar'}" onclick="toggleRuleActive(${'$'}{r.id}, ${'$'}{!r.enabled})">
                                    ${'$'}{r.enabled ? '🟢' : '⚪'}
                                </button>
                                <button class="action-icon-btn delete" title="Excluir" onclick="deleteRule(${'$'}{r.id})">🗑️</button>
                            </div>
                        </div>

                        <div class="item-rule-in">Recebido: ${'$'}{escapeHtml(patText)}</div>
                        <div class="item-rule-out">
                            <span>🤖</span>
                            <span>${'$'}{escapeHtml(replySnippet)}</span>
                        </div>

                        <div class="item-rule-meta-row">
                            ${'$'}{statusBadge}
                            ${'$'}{typeBadge}
                            ${'$'}{targetBadge}
                            ${'$'}{spreadsheetBadge}
                            ${'$'}{scheduleBadge}
                        </div>
                    </div>
                `;
            }).join('');
        }

        function populateRuleForm(ruleId) {
            const r = rulesCache.find(item => item.id == ruleId);
            if (!r) return;

            document.getElementById('rule-form-title').innerText = 'Editar regra #' + r.id;
            document.getElementById('rule-id').value = r.id;
            document.getElementById('rule-enabled').checked = r.enabled;
            document.getElementById('rule-name').value = r.name || '';
            document.getElementById('rule-pattern').value = (r.patterns && r.patterns.length > 0) ? r.patterns.join(', ') : '';

            // Match type radio
            const mRadios = document.getElementsByName('match_type');
            mRadios.forEach(radio => {
                radio.checked = (radio.value === r.matchType);
            });

            // Response type (TEXT, MENU, FLOW, AI)
            const isMenu = r.responseType === 'MENU';
            const isFlow = (r.responseType && r.responseType.toUpperCase() === 'FLOW') || (r.name && r.name.toLowerCase().indexOf('entrar nw') !== -1);
            const isAi = r.responseType && r.responseType.toUpperCase() === 'AI';
            let effectiveType = 'TEXT';
            if (isMenu) effectiveType = 'MENU';
            else if (isFlow) effectiveType = 'FLOW';
            else if (isAi) effectiveType = 'AI';

            const rRadios = document.getElementsByName('response_type');
            rRadios.forEach(radio => {
                radio.checked = (radio.value === effectiveType);
            });
            toggleResponseType(effectiveType);

            document.getElementById('rule-reply').value = r.responseText || '';
            document.getElementById('rule-delay-min').value = (r.delayMin != null) ? r.delayMin : 2;
            document.getElementById('rule-delay-max').value = (r.delayMax != null) ? r.delayMax : 4;
            document.getElementById('rule-priority').value = (r.priority != null) ? r.priority : 0;

            // Recipient target
            const recRadios = document.getElementsByName('recipient_target');
            const targetVal = r.recipientTarget || 'BOTH';
            recRadios.forEach(radio => {
                radio.checked = (radio.value === targetVal);
            });

            // Specific contacts
            const smRadios = document.getElementsByName('specific_match_type');
            const specType = r.specificContactsType || 'CONTAINS';
            smRadios.forEach(radio => {
                radio.checked = (radio.value === specType);
            });
            document.getElementById('rule-specific-contacts').value = r.specificContacts || '';

            // Ignored contacts
            const imRadios = document.getElementsByName('ignored_match_type');
            const ignType = r.ignoredContactsType || 'CONTAINS';
            imRadios.forEach(radio => {
                radio.checked = (radio.value === ignType);
            });
            document.getElementById('rule-ignored-contacts').value = r.ignoredContacts || '';

            // Spreadsheet
            const connectSheet = !!r.connectToSpreadsheet;
            document.getElementById('rule-connect-spreadsheet').checked = connectSheet;
            document.getElementById('rule-spreadsheet-url').value = r.spreadsheetUrl || '';
            document.getElementById('rule-spreadsheet-id-col').value = r.spreadsheetIdColumn || '';
            document.getElementById('rule-spreadsheet-res-col').value = r.spreadsheetResultColumn || '';
            toggleSpreadsheetSection(connectSheet);

            // Schedule
            const schedEnabled = !!r.scheduleEnabled;
            document.getElementById('rule-schedule-enabled').checked = schedEnabled;
            document.getElementById('rule-schedule-start').value = r.startTime || '08:00';
            document.getElementById('rule-schedule-end').value = r.endTime || '18:00';
            toggleScheduleSection(schedEnabled);

            if (isMenu && r.menuData) {
                try {
                    const parsedMenu = JSON.parse(r.menuData);
                    menuOptionsCache = parsedMenu.options || [];
                    renderMenuOptions();
                } catch (_) {}
            }

            renderRulesList();
        }

        function clearRuleForm() {
            document.getElementById('rule-form-title').innerText = 'Criar nova regra';
            document.getElementById('rule-id').value = '0';
            document.getElementById('rule-enabled').checked = true;
            document.getElementById('rule-name').value = '';
            document.getElementById('rule-pattern').value = '';
            document.getElementById('rule-reply').value = '';
            document.getElementById('rule-delay-min').value = 2;
            document.getElementById('rule-delay-max').value = 4;
            document.getElementById('rule-priority').value = 0;

            const recRadios = document.getElementsByName('recipient_target');
            recRadios.forEach(radio => { radio.checked = (radio.value === 'BOTH'); });

            const smRadios = document.getElementsByName('specific_match_type');
            smRadios.forEach(radio => { radio.checked = (radio.value === 'CONTAINS'); });
            document.getElementById('rule-specific-contacts').value = '';

            const imRadios = document.getElementsByName('ignored_match_type');
            imRadios.forEach(radio => { radio.checked = (radio.value === 'CONTAINS'); });
            document.getElementById('rule-ignored-contacts').value = '';

            document.getElementById('rule-connect-spreadsheet').checked = false;
            document.getElementById('rule-spreadsheet-url').value = '';
            document.getElementById('rule-spreadsheet-id-col').value = '';
            document.getElementById('rule-spreadsheet-res-col').value = '';
            toggleSpreadsheetSection(false);

            document.getElementById('rule-schedule-enabled').checked = false;
            document.getElementById('rule-schedule-start').value = '08:00';
            document.getElementById('rule-schedule-end').value = '18:00';
            toggleScheduleSection(false);

            menuOptionsCache = [];
            toggleResponseType('TEXT');
            renderRulesList();
        }

        function toggleResponseType(type) {
            const menuBox = document.getElementById('menu-builder-section');
            if (type === 'MENU') {
                menuBox.style.display = 'block';
                if (menuOptionsCache.length === 0) {
                    menuOptionsCache = [{ key: '1', title: 'Atendimento', responseText: 'Em que podemos ajudar?' }];
                }
                renderMenuOptions();
            } else {
                menuBox.style.display = 'none';
            }

            const replyElem = document.getElementById('rule-reply');
            if (replyElem) {
                replyElem.placeholder = (type === 'AI')
                    ? 'Instruções específicas para a IA responder este gatilho (opcional; se vazio, usa as instruções e planilhas da IA)...'
                    : 'Digite a mensagem de resposta...';
            }

            if (type === 'FLOW') {
                if (replyElem && (!replyElem.value || replyElem.value.trim().length === 0)) {
                    replyElem.value = "Olá #Primeiro_Nome!\n\nEssa é uma mensagem automática 🤖\n\nEm Conecte-se à sua congregação, use as seguintes informações:\n\nNOTA: Nessa tela, na parte inferior toque em Selecionar o idioma (Select Language) e escolha Portuguese (Brazil)\n\nSelecione América do Sul\n\nID da congregação:\n\n#Congregacao_ID\n\nPIN da congregação:\n\n#PIN_Congregacao\n\nPrimeiro nome: #Primeiro_Nome\nPIN: #PIN";
                }
            }
        }

        function toggleSpreadsheetSection(enabled) {
            const sec = document.getElementById('spreadsheet-config-section');
            if (sec) sec.style.display = enabled ? 'block' : 'none';
        }

        function toggleScheduleSection(enabled) {
            const sec = document.getElementById('schedule-config-section');
            if (sec) sec.style.display = enabled ? 'block' : 'none';
        }

        function toggleRecipientTarget(target) {
            // reserved for target change behavior if needed
        }

        function renderMenuOptions() {
            const list = document.getElementById('menu-options-list');
            list.innerHTML = menuOptionsCache.map((opt, idx) => {
                const optKey = opt.key || opt.number || (idx + 1).toString();
                const isBack = opt.action === 'BACK' || (opt.title && opt.title.toLowerCase().indexOf('voltar') !== -1) || optKey === '0';
                const isCancel = opt.action === 'CANCEL' || (opt.title && (opt.title.toLowerCase().indexOf('cancelar') !== -1 || opt.title.toLowerCase().indexOf('encerrar') !== -1));
                const badge = isBack ? '<span style="font-size: 10px; color: #0284c7; font-weight: bold; margin-left: 4px;">[↩️ Voltar]</span>' :
                              (isCancel ? '<span style="font-size: 10px; color: #dc2626; font-weight: bold; margin-left: 4px;">[❌ Cancelar]</span>' : '');

                return `
                <div class="menu-option-row">
                    <input type="text" class="form-control" style="text-align: center; width: 60px;" value="${'$'}{escapeHtml(optKey)}" onchange="updateMenuOpt(${'$'}{idx}, 'key', this.value)" placeholder="Opção">
                    <div style="flex: 1; display: flex; flex-direction: column; gap: 4px;">
                        <input type="text" class="form-control" value="${'$'}{escapeHtml(opt.title || '')}" onchange="updateMenuOpt(${'$'}{idx}, 'title', this.value)" placeholder="Título da Opção">
                        ${'$'}{badge}
                    </div>
                    <input type="text" class="form-control" style="flex: 1;" value="${'$'}{escapeHtml(opt.responseText || '')}" onchange="updateMenuOpt(${'$'}{idx}, 'responseText', this.value)" placeholder="Resposta automática">
                    <button type="button" class="action-icon-btn delete" onclick="removeMenuOpt(${'$'}{idx})">✕</button>
                </div>
            `;
            }).join('');
        }

        function updateMenuOpt(idx, field, val) {
            if (menuOptionsCache[idx]) {
                menuOptionsCache[idx][field] = val;
                if (field === 'key') {
                    menuOptionsCache[idx].number = val;
                }
            }
        }

        function addMenuOptionRow() {
            const nextKey = (menuOptionsCache.length + 1).toString();
            menuOptionsCache.push({ key: nextKey, number: nextKey, title: 'Opção ' + nextKey, responseText: '', action: 'DEFAULT' });
            renderMenuOptions();
        }

        function addBackOptionRow() {
            const hasZero = menuOptionsCache.some(o => (o.key || o.number) === '0');
            const nextKey = hasZero ? (menuOptionsCache.length + 1).toString() : '0';
            menuOptionsCache.push({
                key: nextKey,
                number: nextKey,
                title: 'Voltar ao menu anterior',
                responseText: 'Retornando ao menu anterior...',
                action: 'BACK'
            });
            renderMenuOptions();
        }

        function addCancelOptionRow() {
            const hasNine = menuOptionsCache.some(o => (o.key || o.number) === '9');
            const hasZero = menuOptionsCache.some(o => (o.key || o.number) === '0');
            const nextKey = !hasNine ? '9' : (!hasZero ? '0' : (menuOptionsCache.length + 1).toString());
            menuOptionsCache.push({
                key: nextKey,
                number: nextKey,
                title: 'Cancelar atendimento',
                responseText: 'Atendimento finalizado. Se precisar de mais alguma informação, basta enviar uma mensagem! 👋',
                action: 'CANCEL'
            });
            renderMenuOptions();
        }

        function removeMenuOpt(idx) {
            menuOptionsCache.splice(idx, 1);
            renderMenuOptions();
        }

        async function handleSaveRule(event) {
            event.preventDefault();
            const id = parseInt(document.getElementById('rule-id').value) || 0;
            const name = document.getElementById('rule-name').value.trim();
            const enabled = document.getElementById('rule-enabled').checked;
            const patternStr = document.getElementById('rule-pattern').value.trim();
            const delayMin = parseInt(document.getElementById('rule-delay-min').value) || 2;
            const delayMax = parseInt(document.getElementById('rule-delay-max').value) || 4;
            const priority = parseInt(document.getElementById('rule-priority').value) || 0;

            let matchType = 'CONTAINS';
            document.getElementsByName('match_type').forEach(r => { if (r.checked) matchType = r.value; });

            let responseType = 'TEXT';
            document.getElementsByName('response_type').forEach(r => { if (r.checked) responseType = r.value; });

            const replyText = document.getElementById('rule-reply').value;
            let menuData = '';
            if (responseType === 'MENU') {
                menuData = JSON.stringify({
                    headerText: replyText || 'Selecione uma opção:',
                    options: menuOptionsCache,
                    footerText: ''
                });
            }

            let recipientTarget = 'BOTH';
            document.getElementsByName('recipient_target').forEach(r => { if (r.checked) recipientTarget = r.value; });
            const applyToPrivate = (recipientTarget === 'BOTH' || recipientTarget === 'CONTACTS_ONLY');
            const applyToGroups = (recipientTarget === 'BOTH' || recipientTarget === 'GROUPS_ONLY');

            let specificContactsType = 'CONTAINS';
            document.getElementsByName('specific_match_type').forEach(r => { if (r.checked) specificContactsType = r.value; });
            const specificContacts = document.getElementById('rule-specific-contacts').value.trim();

            let ignoredContactsType = 'CONTAINS';
            document.getElementsByName('ignored_match_type').forEach(r => { if (r.checked) ignoredContactsType = r.value; });
            const ignoredContacts = document.getElementById('rule-ignored-contacts').value.trim();

            const connectToSpreadsheet = document.getElementById('rule-connect-spreadsheet').checked;
            const spreadsheetUrl = document.getElementById('rule-spreadsheet-url').value.trim();
            const spreadsheetIdColumn = document.getElementById('rule-spreadsheet-id-col').value.trim();
            const spreadsheetResultColumn = document.getElementById('rule-spreadsheet-res-col').value.trim();

            const scheduleEnabled = document.getElementById('rule-schedule-enabled').checked;
            const startTime = document.getElementById('rule-schedule-start').value;
            const endTime = document.getElementById('rule-schedule-end').value;

            const patterns = patternStr.split(',').map(s => s.trim()).filter(s => s.length > 0);

            const payload = {
                id: id,
                name: name,
                enabled: enabled,
                patterns: patterns,
                matchType: matchType,
                responseType: responseType,
                responseText: replyText,
                menuData: menuData,
                delayMin: delayMin,
                delayMax: delayMax,
                priority: priority,
                recipientTarget: recipientTarget,
                applyToPrivate: applyToPrivate,
                applyToGroups: applyToGroups,
                specificContactsType: specificContactsType,
                specificContacts: specificContacts,
                ignoredContactsType: ignoredContactsType,
                ignoredContacts: ignoredContacts,
                connectToSpreadsheet: connectToSpreadsheet,
                spreadsheetUrl: spreadsheetUrl,
                spreadsheetIdColumn: spreadsheetIdColumn,
                spreadsheetResultColumn: spreadsheetResultColumn,
                scheduleEnabled: scheduleEnabled,
                startTime: startTime,
                endTime: endTime
            };

            try {
                const res = await fetch('/api/rules', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify(payload)
                });
                const data = await res.json();
                if (data.success) {
                    showToast('Regra salva com sucesso!');
                    loadRules();
                    clearRuleForm();
                } else {
                    showToast(data.error || 'Erro ao salvar regra', false);
                }
            } catch (e) {
                showToast('Falha de comunicação', false);
            }
        }

        async function toggleRuleActive(id, newState) {
            try {
                const res = await fetch('/api/rules/toggle', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({ id: id, isEnabled: newState })
                });
                const data = await res.json();
                if (data.success) {
                    showToast(newState ? 'Regra ativada!' : 'Regra pausada!');
                    loadRules();
                }
            } catch (e) {
                showToast('Erro ao alternar regra', false);
            }
        }

        async function deleteRule(id) {
            if (!confirm('Deseja realmente excluir esta regra?')) return;
            try {
                const res = await fetch('/api/rules/' + id, {
                    method: 'DELETE',
                    headers: { 'X-Auth-Token': authToken }
                });
                const data = await res.json();
                if (data.success) {
                    showToast('Regra excluída');
                    loadRules();
                    clearRuleForm();
                }
            } catch (e) {
                showToast('Erro ao excluir', false);
            }
        }

        // TELA 3: ETIQUETAS
        async function loadTags() {
            try {
                const res = await fetch('/api/tags', {
                    headers: { 'X-Auth-Token': authToken }
                });
                if (!res.ok) return;
                tagsCache = await res.json();
                renderTagsList();
                renderVariableChips();
            } catch (e) {
                console.error(e);
            }
        }

        function renderTagsList() {
            const container = document.getElementById('tags-list-container');
            if (!tagsCache || tagsCache.length === 0) {
                container.innerHTML = '<div class="empty-table-msg">Nenhuma etiqueta cadastrada. Crie uma ao lado!</div>';
                return;
            }

            const currentTagId = document.getElementById('tag-id').value;

            container.innerHTML = tagsCache.map(t => {
                const isSelected = currentTagId === t.id;
                return `
                    <div class="item-card ${'$'}{isSelected ? 'selected' : ''}" onclick="populateTagForm('${'$'}{t.id}')">
                        <div class="item-header-row">
                            <div style="flex: 1;">
                                <div class="item-tag-name">Tag: ${'$'}{escapeHtml(t.tag)}</div>
                                <div class="item-msg-snippet">Mensagem: ${'$'}{escapeHtml(t.message)}</div>
                            </div>
                            <div class="item-actions" onclick="event.stopPropagation()">
                                <button class="action-icon-btn delete" title="Excluir" onclick="deleteTag('${'$'}{t.id}')">🗑️</button>
                            </div>
                        </div>
                    </div>
                `;
            }).join('');
        }

        function renderVariableChips() {
            const container = document.getElementById('variable-chips-container');
            const defaultTags = [
                '#Primeiro_Nome', '#Nome', '#Sobrenome', '#Data', '#Hora', '#Quebra_Linha'
            ];

            let html = defaultTags.map(t => `<button type="button" class="chip-btn" onclick="insertTagIntoReply('${'$'}{t}')">${'$'}{t}</button>`).join('');

            if (tagsCache && tagsCache.length > 0) {
                html += tagsCache.map(t => `<button type="button" class="chip-btn custom-tag" title="${'$'}{escapeHtml(t.message)}" onclick="insertTagIntoReply('${'$'}{t.tag}')">${'$'}{escapeHtml(t.tag)}</button>`).join('');
            }

            container.innerHTML = html;
        }

        function insertTagIntoReply(tagStr) {
            const textarea = document.getElementById('rule-reply');
            const start = textarea.selectionStart || 0;
            const end = textarea.selectionEnd || 0;
            const text = textarea.value;

            textarea.value = text.substring(0, start) + tagStr + text.substring(end);
            textarea.focus();
            textarea.selectionStart = textarea.selectionEnd = start + tagStr.length;
        }

        function populateTagForm(tagId) {
            const t = tagsCache.find(item => item.id === tagId);
            if (!t) return;

            document.getElementById('tag-form-title').innerText = 'Editar etiqueta';
            document.getElementById('tag-id').value = t.id;
            document.getElementById('tag-name').value = t.tag;
            document.getElementById('tag-message').value = t.message;
            renderTagsList();
        }

        function clearTagForm() {
            document.getElementById('tag-form-title').innerText = 'Criar nova etiqueta';
            document.getElementById('tag-id').value = '';
            document.getElementById('tag-name').value = '';
            document.getElementById('tag-message').value = '';
            renderTagsList();
        }

        async function handleSaveTag(event) {
            event.preventDefault();
            const id = document.getElementById('tag-id').value.trim();
            const tag = document.getElementById('tag-name').value.trim();
            const message = document.getElementById('tag-message').value.trim();

            try {
                const res = await fetch('/api/tags', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({ id: id, tag: tag, message: message })
                });
                const data = await res.json();
                if (data.success) {
                    showToast('Etiqueta salva!');
                    loadTags();
                    clearTagForm();
                } else {
                    showToast(data.error || 'Erro ao salvar', false);
                }
            } catch (e) {
                showToast('Falha na requisição', false);
            }
        }

        async function deleteTag(tagId) {
            if (!confirm('Deseja excluir esta etiqueta?')) return;
            try {
                const res = await fetch('/api/tags/' + tagId, {
                    method: 'DELETE',
                    headers: { 'X-Auth-Token': authToken }
                });
                const data = await res.json();
                if (data.success) {
                    showToast('Etiqueta removida');
                    loadTags();
                    clearTagForm();
                }
            } catch (e) {
                showToast('Erro ao excluir', false);
            }
        }

        // TELA 4: RELATÓRIOS
        function toggleReportDateInputs(checked) {
            document.getElementById('report-date-inputs').style.display = checked ? 'flex' : 'none';
        }

        async function loadReportData() {
            let type = 'INDIVIDUAL';
            document.getElementsByName('report_type').forEach(r => { if (r.checked) type = r.value; });

            const dateFilter = document.getElementById('report-date-toggle').checked;
            const startDate = document.getElementById('report-start-date').value;
            const endDate = document.getElementById('report-end-date').value;

            let url = `/api/reports?type=${'$'}{type}&dateFilter=${'$'}{dateFilter}`;
            if (startDate) url += `&startDate=${'$'}{startDate}`;
            if (endDate) url += `&endDate=${'$'}{endDate}`;

            try {
                const res = await fetch(url, {
                    headers: { 'X-Auth-Token': authToken }
                });
                if (!res.ok) return;
                const data = await res.json();

                document.getElementById('report-count-badge').innerText = data.length + ' registros';
                const tbody = document.getElementById('table-reports-body');

                if (data.length > 0) {
                    tbody.innerHTML = data.map(m => `
                        <tr>
                            <td style="white-space: nowrap; font-size: 13px; color: var(--text-muted);">${'$'}{m.dateFormatted}</td>
                            <td><span class="card-title-badge">${'$'}{m.isGroup ? 'Grupo' : 'Individual'}</span></td>
                            <td><strong>${'$'}{escapeHtml(m.sender)}</strong></td>
                            <td style="color: ${'$'}{m.direction === 'INCOMING' ? 'var(--accent-blue)' : 'var(--primary-dark)'}; font-weight: 700;">
                                ${'$'}{m.direction === 'INCOMING' ? 'Recebida' : 'Resposta'}
                            </td>
                            <td>${'$'}{escapeHtml(m.text)}</td>
                        </tr>
                    `).join('');
                } else {
                    tbody.innerHTML = '<tr><td colspan="5" class="empty-table-msg">Nenhum registro encontrado para os filtros selecionados.</td></tr>';
                }
            } catch (e) {
                console.error(e);
            }
        }

        async function resetReportHistory() {
            if (!confirm('Atenção: deseja realmente limpar todo o histórico de mensagens e relatórios?')) return;
            try {
                const res = await fetch('/api/reports/reset', {
                    method: 'POST',
                    headers: { 'X-Auth-Token': authToken }
                });
                const data = await res.json();
                if (data.success) {
                    showToast('Histórico reiniciado');
                    loadReportData();
                    loadDashboardStats();
                }
            } catch (e) {
                showToast('Erro ao reiniciar histórico', false);
            }
        }

        function exportCsv() {
            window.location.href = '/api/export/csv?token=' + encodeURIComponent(authToken);
        }

        // TELA 5: SIMULADOR
        async function handleSendSimulatorMessage(event) {
            event.preventDefault();
            const input = document.getElementById('sim-input-text');
            const text = input.value.trim();
            if (!text) return;

            const sender = document.getElementById('sim-sender-name').value.trim() || 'Carlos Silva';
            const isGroup = document.getElementById('sim-is-group').checked;

            addSimulatorBubble(text, 'incoming');
            input.value = '';

            try {
                const res = await fetch('/api/simulate', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({
                        text: text,
                        sender: sender,
                        isGroup: isGroup
                    })
                });
                const data = await res.json();
                if (data.replyText) {
                    setTimeout(() => {
                        addSimulatorBubble(data.replyText, 'outgoing');
                    }, 400);
                }
            } catch (e) {
                addSimulatorBubble('⚠️ Erro ao simular resposta', 'outgoing');
            }
        }

        function addSimulatorBubble(text, direction) {
            const container = document.getElementById('simulator-messages');
            const bubble = document.createElement('div');
            bubble.className = 'chat-bubble ' + direction;
            bubble.innerText = text;
            container.appendChild(bubble);
            container.scrollTop = container.scrollHeight;
        }

        function clearSimulatorChat() {
            document.getElementById('simulator-messages').innerHTML = `
                <div class="chat-bubble incoming">
                    Chat limpo. Digite uma mensagem abaixo para testar!
                </div>
            `;
        }

        // UTILITY: ESCAPE HTML
        function escapeHtml(str) {
            if (!str) return '';
            return str
                .replace(/&/g, "&amp;")
                .replace(/</g, "&lt;")
                .replace(/>/g, "&gt;")
                .replace(/"/g, "&quot;")
                .replace(/'/g, "&#039;");
        }

        // ==================== TOMADA INTELIGENTE TUYA & BATERIA ====================
        function toggleTuyaSecurityFields() {
            const isProxy = document.getElementById('tuya-use-backend-proxy').checked;
            document.getElementById('tuya-backend-fields').style.display = isProxy ? 'block' : 'none';
            document.getElementById('tuya-direct-fields').style.display = isProxy ? 'none' : 'block';
        }

        async function loadTuyaSettings() {
            try {
                const res = await fetch('/api/tuya', {
                    headers: { 'X-Auth-Token': authToken }
                });
                const data = await res.json();

                document.getElementById('tuya-enabled-switch').checked = !!data.enabled;
                document.getElementById('tuya-use-backend-proxy').checked = !!data.useBackendProxy;
                toggleTuyaSecurityFields();

                document.getElementById('tuya-backend-url').value = data.backendUrl || '';
                if (data.hasBackendAuthToken) {
                    document.getElementById('tuya-backend-auth-token').placeholder = '•••••••• (Já configurado, deixe em branco para manter)';
                }

                document.getElementById('tuya-min-battery').value = data.minBattery || 20;
                document.getElementById('tuya-max-battery').value = data.maxBattery || 85;
                document.getElementById('tuya-client-id').value = data.clientId || '';
                document.getElementById('tuya-device-id').value = data.deviceId || '';
                document.getElementById('tuya-region').value = data.region || 'us';

                if (data.hasClientSecret) {
                    document.getElementById('tuya-client-secret').placeholder = '•••••••• (Já configurado, deixe em branco para manter)';
                }

                if (data.batteryLevel !== undefined && data.batteryLevel >= 0) {
                    document.getElementById('tuya-view-battery').innerText = data.batteryLevel + '%';
                    document.getElementById('tuya-view-status').innerText = data.batteryCharging ? ('⚡ Carregando (' + data.batteryPlug + ')') : '🔋 Desconectado';
                    document.getElementById('tuya-view-status').style.color = data.batteryCharging ? '#10B981' : '#64748B';
                }

                document.getElementById('tuya-view-last-action').innerText = data.lastAction || 'Nenhuma ação executada ainda';
                document.getElementById('tuya-view-last-error').innerText = data.lastError ? ('⚠️ ' + data.lastError) : '';
            } catch (e) {
                showToast('Erro ao carregar configurações da Tuya', false);
            }
        }

        async function saveTuyaSettingsFromWeb(e) {
            e.preventDefault();
            const enabled = document.getElementById('tuya-enabled-switch').checked;
            const useBackendProxy = document.getElementById('tuya-use-backend-proxy').checked;
            const backendUrl = document.getElementById('tuya-backend-url').value.trim();
            const backendAuthToken = document.getElementById('tuya-backend-auth-token').value.trim();
            const minBattery = parseInt(document.getElementById('tuya-min-battery').value) || 20;
            const maxBattery = parseInt(document.getElementById('tuya-max-battery').value) || 85;
            const clientId = document.getElementById('tuya-client-id').value.trim();
            const clientSecret = document.getElementById('tuya-client-secret').value.trim();
            const deviceId = document.getElementById('tuya-device-id').value.trim();
            const region = document.getElementById('tuya-region').value.trim();

            try {
                const res = await fetch('/api/tuya', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({
                        enabled: enabled,
                        useBackendProxy: useBackendProxy,
                        backendUrl: backendUrl,
                        backendAuthToken: backendAuthToken,
                        minBattery: minBattery,
                        maxBattery: maxBattery,
                        clientId: clientId,
                        clientSecret: clientSecret,
                        deviceId: deviceId,
                        region: region
                    })
                });
                const data = await res.json();
                if (data.success) {
                    showToast('Configurações da Tuya salvas com sucesso!');
                    loadTuyaSettings();
                } else {
                    showToast('Erro ao salvar: ' + (data.error || 'Erro desconhecido'), false);
                }
            } catch (err) {
                showToast('Falha na comunicação com o servidor', false);
            }
        }

        async function triggerTuyaPowerWeb(turnOn) {
            const actionStr = turnOn ? 'LIGAR' : 'DESLIGAR';
            showToast('Enviando comando para ' + actionStr + ' tomada...');
            try {
                const res = await fetch('/api/tuya/power', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({ turnOn: turnOn })
                });
                const data = await res.json();
                if (data.success) {
                    showToast('Tomada ' + actionStr + ' com sucesso!');
                    loadTuyaSettings();
                } else {
                    showToast('Falha: ' + (data.error || 'Erro ao conectar à Tuya Cloud'), false);
                }
            } catch (err) {
                showToast('Falha na rede ao acionar tomada', false);
            }
        }

        // ==================== ASSISTENTE IA (GEMINI) ====================
        let aiSpreadsheetsCache = [];
        let aiSpreadsheetStatusesCache = {};
        let aiSpreadsheetNamesCache = {};
        let aiDefaultPromptCache = '';
        let aiDefaultGreetingCache = '';
        let aiDefaultHandoffMessageCache = '';
        let aiDefaultHandoffKeywordsCache = [];

        function mergePendingAiSpreadsheets() {
            const inputEl = document.getElementById('ai-spreadsheet-input');
            const raw = inputEl ? inputEl.value : '';
            const pending = raw
                .split(/\r?\n/)
                .map(s => s.trim())
                .filter(s => s.length > 0);
            const merged = [];
            aiSpreadsheetsCache.concat(pending).forEach(item => {
                if (item && merged.indexOf(item) === -1) merged.push(item);
            });
            return merged;
        }

        function renderAiSpreadsheetsList() {
            const container = document.getElementById('ai-spreadsheets-list');
            if (!container) return;
            container.innerHTML = '';

            if (!aiSpreadsheetsCache || aiSpreadsheetsCache.length === 0) {
                const emptyDiv = document.createElement('div');
                emptyDiv.className = 'empty-table-msg';
                emptyDiv.textContent = 'Nenhuma planilha adicionada ainda.';
                container.appendChild(emptyDiv);
                return;
            }

            aiSpreadsheetsCache.forEach((url, idx) => {
                const card = document.createElement('div');
                card.style.cssText = 'background:#F8FAFC; border:1px solid var(--card-border); border-radius:10px; padding:10px 12px; margin-bottom:8px;';

                const topRow = document.createElement('div');
                topRow.style.cssText = 'display:flex; justify-content:space-between; align-items:flex-start; gap:8px;';

                const infoCol = document.createElement('div');
                infoCol.style.cssText = 'flex:1; min-width:0;';

                const st = aiSpreadsheetStatusesCache[url];
                const resolvedSheetName = (st && st.name) ? st.name : (aiSpreadsheetNamesCache[url] || '');

                const titleEl = document.createElement('div');
                titleEl.style.cssText = 'font-size:12px; font-weight:800; color:var(--primary-dark);';
                titleEl.textContent = resolvedSheetName || ('Planilha ' + (idx + 1));

                const urlEl = document.createElement('div');
                urlEl.style.cssText = 'font-size:11px; color:var(--text-main); word-break:break-all; margin-top:2px;';
                urlEl.textContent = url;

                infoCol.appendChild(titleEl);
                infoCol.appendChild(urlEl);

                const delBtn = document.createElement('button');
                delBtn.type = 'button';
                delBtn.className = 'action-icon-btn delete';
                delBtn.title = 'Remover planilha';
                delBtn.textContent = '✕';
                delBtn.onclick = () => removeAiSpreadsheetAt(idx);

                topRow.appendChild(infoCol);
                topRow.appendChild(delBtn);
                card.appendChild(topRow);

                if (st) {
                    const stEl = document.createElement('div');
                    stEl.style.cssText = 'font-size:11px; font-weight:600; margin-top:6px; color:' + (st.success ? '#15803D' : '#B91C1C') + ';';
                    if (st.success) {
                        const colsPreview = (st.headers || []).slice(0, 4).join(', ');
                        stEl.textContent = '✅ ' + st.rowCount + ' linhas carregadas' + (colsPreview ? ' (' + colsPreview + ')' : '');
                    } else {
                        stEl.textContent = '⚠️ ' + (st.errorMessage || 'Erro ao acessar planilha');
                    }
                    card.appendChild(stEl);
                }

                container.appendChild(card);
            });
        }

        async function loadAiSettings() {
            try {
                const res = await fetch('/api/ai', {
                    headers: { 'X-Auth-Token': authToken }
                });
                if (!res.ok) return;
                const data = await res.json();

                document.getElementById('ai-triggers-enabled').checked = !!data.aiTriggersEnabled;
                document.getElementById('ai-enhance-text-rules').checked = !!data.enhanceTextRulesWithAi;
                document.getElementById('ai-auto-reply-no-match').checked = !!data.autoReplyOnNoMatch;
                document.getElementById('ai-include-rules-context').checked = data.includeRulesContext !== false;
                document.getElementById('ai-reply-in-groups').checked = !!data.replyInGroups;
                document.getElementById('ai-add-signature').checked = !!data.addAiSignature;

                const toneRadios = document.getElementsByName('ai_tone');
                toneRadios.forEach(r => { r.checked = (r.value === (data.tone || 'FRIENDLY')); });

                aiDefaultPromptCache = data.defaultSystemPrompt || '';
                document.getElementById('ai-system-prompt').value = data.systemPrompt || aiDefaultPromptCache;

                document.getElementById('ai-assistant-name').value = data.assistantName || data.defaultAssistantName || 'Alice';
                document.getElementById('ai-owner-name').value = data.ownerName || data.defaultOwnerName || 'Ton';

                aiDefaultGreetingCache = data.defaultGreetingTemplate || '';
                document.getElementById('ai-greeting-enabled').checked = data.greetingEnabled !== false;
                document.getElementById('ai-greeting-first-contact').checked = data.greetOnlyOnFirstContact !== false;
                document.getElementById('ai-greeting-inactivity-hours').value = data.greetingInactivityHours || 24;
                document.getElementById('ai-greeting-template').value = data.greetingTemplate || aiDefaultGreetingCache;

                aiDefaultHandoffMessageCache = data.defaultHandoffMessage || '';
                aiDefaultHandoffKeywordsCache = Array.isArray(data.defaultHandoffKeywords) ? data.defaultHandoffKeywords : [];
                document.getElementById('ai-handoff-enabled').checked = data.handoffEnabled !== false;
                document.getElementById('ai-handoff-notify').checked = data.handoffNotifyOnTransfer !== false;
                document.getElementById('ai-handoff-auto-resume-hours').value = data.handoffAutoResumeHours || 24;
                document.getElementById('ai-handoff-message').value = data.handoffMessage || aiDefaultHandoffMessageCache;
                const kwList = Array.isArray(data.handoffHumanKeywords) ? data.handoffHumanKeywords : aiDefaultHandoffKeywordsCache;
                document.getElementById('ai-handoff-keywords').value = kwList.join('\n');

                document.getElementById('ai-audio-transcription-enabled').checked = data.audioTranscriptionEnabled !== false;
                document.getElementById('ai-audio-transcription-lang').value = data.audioTranscriptionLanguage || 'Português (Brasil)';

                aiSpreadsheetsCache = Array.isArray(data.knowledgeSpreadsheetUrls) ? data.knowledgeSpreadsheetUrls.slice() : [];
                aiSpreadsheetNamesCache = (data.spreadsheetNames && typeof data.spreadsheetNames === 'object') ? data.spreadsheetNames : {};
                renderAiSpreadsheetsList();
                if (aiSpreadsheetsCache.some(u => !aiSpreadsheetStatusesCache[u])) {
                    verifyAiSpreadsheetsFromWeb(true);
                }
            } catch (e) {
                showToast('Erro ao carregar configurações da IA', false);
            }
        }

        function resetAiDefaultPrompt() {
            if (aiDefaultPromptCache) {
                document.getElementById('ai-system-prompt').value = aiDefaultPromptCache;
                showToast('Instruções padrão restauradas (clique em Salvar para aplicar)');
            }
        }

        function resetAiDefaultGreeting() {
            if (aiDefaultGreetingCache) {
                document.getElementById('ai-greeting-template').value = aiDefaultGreetingCache;
                showToast('Saudação padrão restaurada (clique em Salvar para aplicar)');
            }
        }

        function resetAiDefaultHandoffMessage() {
            if (aiDefaultHandoffMessageCache) {
                document.getElementById('ai-handoff-message').value = aiDefaultHandoffMessageCache;
                showToast('Mensagem de transferência restaurada (clique em Salvar para aplicar)');
            }
        }

        function resetAiDefaultHandoffKeywords() {
            if (aiDefaultHandoffKeywordsCache && aiDefaultHandoffKeywordsCache.length > 0) {
                document.getElementById('ai-handoff-keywords').value = aiDefaultHandoffKeywordsCache.join('\n');
                showToast('Frases padrão restauradas (clique em Salvar para aplicar)');
            }
        }

        function collectAiPayloadFromForm(mergedSheets) {
            let selectedTone = 'FRIENDLY';
            document.getElementsByName('ai_tone').forEach(r => { if (r.checked) selectedTone = r.value; });

            const rawKeywords = (document.getElementById('ai-handoff-keywords').value || '')
                .split(/\r?\n/)
                .map(s => s.trim())
                .filter(s => s.length > 0);

            return {
                aiTriggersEnabled: document.getElementById('ai-triggers-enabled').checked,
                enhanceTextRulesWithAi: document.getElementById('ai-enhance-text-rules').checked,
                autoReplyOnNoMatch: document.getElementById('ai-auto-reply-no-match').checked,
                includeRulesContext: document.getElementById('ai-include-rules-context').checked,
                replyInGroups: document.getElementById('ai-reply-in-groups').checked,
                addAiSignature: document.getElementById('ai-add-signature').checked,
                tone: selectedTone,
                systemPrompt: document.getElementById('ai-system-prompt').value,
                knowledgeSpreadsheetUrls: mergedSheets,
                assistantName: document.getElementById('ai-assistant-name').value.trim() || 'Alice',
                ownerName: document.getElementById('ai-owner-name').value.trim() || 'Ton',
                greetingEnabled: document.getElementById('ai-greeting-enabled').checked,
                greetOnlyOnFirstContact: document.getElementById('ai-greeting-first-contact').checked,
                greetingInactivityHours: parseInt(document.getElementById('ai-greeting-inactivity-hours').value, 10) || 24,
                greetingTemplate: document.getElementById('ai-greeting-template').value,
                handoffEnabled: document.getElementById('ai-handoff-enabled').checked,
                handoffNotifyOnTransfer: document.getElementById('ai-handoff-notify').checked,
                handoffAutoResumeHours: parseInt(document.getElementById('ai-handoff-auto-resume-hours').value, 10) || 24,
                handoffMessage: document.getElementById('ai-handoff-message').value,
                handoffHumanKeywords: rawKeywords,
                audioTranscriptionEnabled: document.getElementById('ai-audio-transcription-enabled').checked,
                audioTranscriptionLanguage: document.getElementById('ai-audio-transcription-lang').value.trim() || 'Português (Brasil)'
            };
        }

        async function persistAiSettingsPayload(payload, successMsg) {
            const res = await fetch('/api/ai', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'X-Auth-Token': authToken
                },
                body: JSON.stringify(payload)
            });
            const data = await res.json();
            if (data.success) {
                if (successMsg) showToast(successMsg);
                return true;
            } else {
                showToast('Erro ao salvar IA: ' + (data.error || 'Erro desconhecido'), false);
                return false;
            }
        }

        async function saveAiSettingsFromWeb(event) {
            if (event) event.preventDefault();
            const mergedSheets = mergePendingAiSpreadsheets();
            aiSpreadsheetsCache = mergedSheets;
            const inputEl = document.getElementById('ai-spreadsheet-input');
            if (inputEl) inputEl.value = '';
            renderAiSpreadsheetsList();

            const payload = collectAiPayloadFromForm(mergedSheets);
            try {
                await persistAiSettingsPayload(payload, 'Configurações da IA salvas com sucesso!');
            } catch (e) {
                showToast('Falha na comunicação com o servidor', false);
            }
        }

        async function addAiSpreadsheetsFromInput() {
            const inputEl = document.getElementById('ai-spreadsheet-input');
            if (!inputEl || !inputEl.value.trim()) {
                showToast('Cole ao menos um link de planilha antes de adicionar.', false);
                return;
            }
            const merged = mergePendingAiSpreadsheets();
            aiSpreadsheetsCache = merged;
            inputEl.value = '';
            renderAiSpreadsheetsList();
            try {
                await persistAiSettingsPayload(collectAiPayloadFromForm(merged), 'Planilha adicionada e salva!');
                verifyAiSpreadsheetsFromWeb(true);
            } catch (e) {
                showToast('Erro ao salvar planilha', false);
            }
        }

        async function removeAiSpreadsheetAt(index) {
            aiSpreadsheetsCache = aiSpreadsheetsCache.filter((_, i) => i !== index);
            renderAiSpreadsheetsList();
            try {
                await persistAiSettingsPayload(collectAiPayloadFromForm(aiSpreadsheetsCache), 'Planilha removida!');
            } catch (e) {
                showToast('Erro ao remover planilha', false);
            }
        }

        async function verifyAiSpreadsheetsFromWeb(silent = false) {
            const merged = mergePendingAiSpreadsheets();
            if (merged.length === 0) {
                if (!silent) showToast('Adicione pelo menos uma planilha para verificar.', false);
                return;
            }
            const inputEl = document.getElementById('ai-spreadsheet-input');
            if (inputEl && inputEl.value.trim()) {
                aiSpreadsheetsCache = merged;
                inputEl.value = '';
                renderAiSpreadsheetsList();
                await persistAiSettingsPayload(collectAiPayloadFromForm(merged), null);
            }

            const btn = document.getElementById('ai-verify-sheets-btn');
            if (btn) btn.disabled = true;
            if (!silent) showToast('Verificando planilhas...');

            try {
                const res = await fetch('/api/ai/spreadsheets/verify', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({ urls: merged })
                });
                const data = await res.json();
                if (data.success && Array.isArray(data.statuses)) {
                    data.statuses.forEach(st => {
                        aiSpreadsheetStatusesCache[st.urlOrSource] = st;
                        if (st.name) aiSpreadsheetNamesCache[st.urlOrSource] = st.name;
                    });
                    renderAiSpreadsheetsList();
                    if (!silent) {
                        const okCount = data.statuses.filter(s => s.success).length;
                        showToast(okCount + ' de ' + data.statuses.length + ' planilha(s) verificada(s)!', okCount === data.statuses.length);
                    }
                } else {
                    if (!silent) showToast(data.error || 'Erro ao verificar planilhas', false);
                }
            } catch (e) {
                if (!silent) showToast('Falha ao verificar planilhas', false);
            } finally {
                if (btn) btn.disabled = false;
            }
        }

        async function runAiTestFromWeb() {
            const msg = document.getElementById('ai-test-message').value.trim();
            const senderName = document.getElementById('ai-test-sender').value.trim() || 'Maria Silva';
            if (!msg) {
                showToast('Digite uma mensagem de exemplo para testar a IA.', false);
                return;
            }

            const btn = document.getElementById('ai-run-test-btn');
            const box = document.getElementById('ai-test-result-box');
            const titleEl = document.getElementById('ai-test-result-title');
            const textEl = document.getElementById('ai-test-result-text');

            if (btn) btn.disabled = true;
            box.style.display = 'block';
            titleEl.style.color = 'var(--primary-dark)';
            titleEl.textContent = '⏳ Consultando Gemini...';
            textEl.textContent = 'Aguarde alguns segundos...';

            const mergedSheets = mergePendingAiSpreadsheets();
            const draftSettings = collectAiPayloadFromForm(mergedSheets);

            try {
                const res = await fetch('/api/ai/test', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'X-Auth-Token': authToken
                    },
                    body: JSON.stringify({
                        message: msg,
                        senderName: senderName,
                        draftSettings: draftSettings
                    })
                });
                const rawText = await res.text();
                let data = {};
                try {
                    data = rawText ? JSON.parse(rawText) : {};
                } catch (_) {
                    data = { success: false, error: rawText || ('Erro HTTP ' + res.status) };
                }
                if (res.ok && data.success) {
                    titleEl.style.color = 'var(--primary-dark)';
                    titleEl.textContent = '✨ Resposta da IA:';
                    textEl.textContent = data.reply || '';
                } else {
                    titleEl.style.color = '#B91C1C';
                    titleEl.textContent = '⚠️ Erro ao testar IA:';
                    textEl.textContent = data.error || ('Falha desconhecida (HTTP ' + res.status + ').');
                }
            } catch (e) {
                titleEl.style.color = '#B91C1C';
                titleEl.textContent = '⚠️ Falha de comunicação:';
                textEl.textContent = 'Não foi possível conectar ao servidor do aplicativo.';
            } finally {
                if (btn) btn.disabled = false;
            }
        }

        // INIT
        window.addEventListener('DOMContentLoaded', () => {
            checkAuthStatus();
        });
    </script>
</body>
</html>
        """.trimIndent()
    }
}
