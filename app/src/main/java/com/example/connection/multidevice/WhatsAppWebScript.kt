package com.example.connection.multidevice

object WhatsAppWebScript {

    val JS_INJECTION: String = """
(function() {
    if (window.__whatsBotInjected) {
        console.log("[WhatsBot] Motor já injetado anteriormente, reativando verificações...");
        if (typeof window.__whatsBotStartPolling === 'function') {
            window.__whatsBotStartPolling();
        }
        return;
    }
    window.__whatsBotInjected = true;

    console.log("[WhatsBot] Injetando motor Multi-Device WhatsApp Web robusto...");

    const processedMsgIds = new Set();
    let currentPairingCode = null;
    let isPairingInProgress = false;

    function notifyAndroid(action, data) {
        try {
            if (window.AndroidBridge) {
                if (action === 'status') {
                    window.AndroidBridge.onStatusChanged(data.status, data.details || '');
                } else if (action === 'pairing_code') {
                    window.AndroidBridge.onPairingCodeReceived(data.code);
                } else if (action === 'text') {
                    window.AndroidBridge.onTextMessage(data.id, data.contactId, data.senderName, data.text, data.isGroup || false);
                } else if (action === 'audio') {
                    window.AndroidBridge.onAudioMessage(data.id, data.contactId, data.senderName, data.audioBase64, data.mimeType || 'audio/ogg', data.isGroup || false);
                } else if (action === 'log') {
                    window.AndroidBridge.onLog(data.tag || 'JS', data.msg);
                }
            }
        } catch (e) {
            console.error("[WhatsBot] Erro ao comunicar com AndroidBridge:", e);
        }
    }

    function simulateClick(el) {
        if (!el) return;
        try {
            el.focus && el.focus();
            const opts = { bubbles: true, cancelable: true, view: window };
            el.dispatchEvent(new MouseEvent('pointerdown', opts));
            el.dispatchEvent(new MouseEvent('mousedown', opts));
            el.dispatchEvent(new MouseEvent('pointerup', opts));
            el.dispatchEvent(new MouseEvent('mouseup', opts));
            el.dispatchEvent(new MouseEvent('click', opts));
            el.click && el.click();
        } catch (e) {
            try { el.click(); } catch (_) {}
        }
    }

    // Define valor em input controlado por React 16+
    function setReactInputValue(input, value) {
        if (!input) return false;
        try {
            input.focus();
            const lastValue = input.value;
            input.value = value;
            
            // Invoca o setter nativo do protótipo HTMLInputElement para contornar o React _valueTracker
            const tracker = input._valueTracker;
            if (tracker) {
                tracker.setValue(lastValue);
            }
            
            const prototype = Object.getPrototypeOf(input);
            const valueSetter = Object.getOwnPropertyDescriptor(prototype, 'value')?.set ||
                                Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set;
            if (valueSetter) {
                valueSetter.call(input, value);
            }

            input.dispatchEvent(new Event('input', { bubbles: true }));
            input.dispatchEvent(new Event('change', { bubbles: true }));
            input.dispatchEvent(new KeyboardEvent('keydown', { bubbles: true, key: value.slice(-1) || '0' }));
            input.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: value.slice(-1) || '0' }));
            return true;
        } catch (err) {
            console.error("[WhatsBot] Erro ao definir valor no input React:", err);
            try {
                input.value = value;
                input.dispatchEvent(new Event('input', { bubbles: true }));
                input.dispatchEvent(new Event('change', { bubbles: true }));
                return true;
            } catch (_) {
                return false;
            }
        }
    }

    function findPhoneNumberLink() {
        const testIdEl = document.querySelector('[data-testid*="phone-number"], [data-testid*="link-device"], [data-testid*="phone_number"]');
        if (testIdEl) return testIdEl;

        const candidates = Array.from(document.querySelectorAll('span, div[role="button"], button, a, p, div'));
        for (const el of candidates) {
            const text = (el.textContent || "").trim().toLowerCase();
            if (
                text.includes("conectar com n") ||
                text.includes("conectar com um n") ||
                text.includes("link with phone") ||
                text.includes("link with a phone") ||
                text.includes("entrar com n") ||
                text.includes("conectar usando n") ||
                text.includes("número de telefone") ||
                text.includes("numero de telefone")
            ) {
                return el.closest('button, div[role="button"], a') || el;
            }
        }
        return null;
    }

    function isPhoneNumberScreen() {
        const inputs = Array.from(document.querySelectorAll('input:not([type="hidden"])'));
        const bodyText = (document.body.innerText || "").toLowerCase();
        const hasPhoneWords = bodyText.includes("inserir número") || 
                             bodyText.includes("insira o número") || 
                             bodyText.includes("enter phone number") ||
                             bodyText.includes("selecione um país") ||
                             bodyText.includes("select a country") ||
                             bodyText.includes("código do país") ||
                             bodyText.includes("avançar");
        return inputs.length > 0 && (hasPhoneWords || inputs.length === 1);
    }

    const BLOCKED_WORDS = new Set([
        "DOWNLOAD", "WHATSAPP", "SETTINGS", "SECURITY", "PASSWORD",
        "CONTINUE", "FACEBOOK", "BUSINESS", "MESSAGES", "PLATFORM",
        "FEATURES", "HELPINFO", "KEYBOARD", "OVERVIEW", "DEVICES",
        "COMPUTAD", "TELEFONE", "CONECTAR", "AVANCAR", "CANCELAR",
        "CELLULAR", "REGISTER", "NAVIGATE", "INTERNAL"
    ]);

    function isValidPairingCode(code) {
        if (!code || code.length !== 8) return false;
        const upper = code.toUpperCase();
        if (BLOCKED_WORDS.has(upper)) return false;
        if (!/^[A-Z0-9]{8}$/.test(upper)) return false;
        return true;
    }

    function scanPairingCodeOnScreen() {
        // Método 1: Busca em elementos dedicados com data-testid ou data-pairing-code
        const codeEls = document.querySelectorAll('[data-pairing-code], [data-testid*="pairing-code"], [data-testid*="link-device-pairing"], div[aria-details*="code"]');
        for (const el of codeEls) {
            const raw = (el.textContent || "").trim();
            const clean = raw.replace(/[^A-Za-z0-9]/g, '').toUpperCase();
            if (isValidPairingCode(clean)) {
                return clean.substring(0, 4) + "-" + clean.substring(4, 8);
            }
        }

        // Método 2: Procura por containers com spans individuais alfanuméricos
        const containers = document.querySelectorAll('div[data-testid*="code"], div[dir="ltr"], main, [role="main"], div');
        for (const container of containers) {
            if (container.children.length === 8 || container.children.length === 9) {
                const charSpans = Array.from(container.querySelectorAll('span, div')).filter(s => {
                    const txt = (s.textContent || "").trim();
                    return txt.length === 1 && /^[A-Z0-9]$/i.test(txt);
                });

                if (charSpans.length === 8) {
                    let codeCandidate = "";
                    for (let j = 0; j < 8; j++) {
                        codeCandidate += (charSpans[j].textContent || "").trim().toUpperCase();
                    }
                    if (isValidPairingCode(codeCandidate)) {
                        return codeCandidate.substring(0, 4) + "-" + codeCandidate.substring(4, 8);
                    }
                }
            }
        }

        return null;
    }

    function checkForErrors() {
        const bodyText = (document.body.innerText || "").toLowerCase();
        if (bodyText.includes("número de telefone inválido") || bodyText.includes("invalid phone number")) {
            return "Número de telefone inválido no WhatsApp Web";
        }
        if (bodyText.includes("tente novamente mais tarde") || bodyText.includes("try again later")) {
            return "Muitas tentativas. O WhatsApp pediu para tentar mais tarde.";
        }
        if (bodyText.includes("verifique sua conexão") || bodyText.includes("check your internet")) {
            return "Sem conexão com a internet no WhatsApp Web";
        }
        return null;
    }

    function checkLoginStatus() {
        const paneSide = document.querySelector('#pane-side, [data-testid="chat-list"], div[role="navigation"]');
        if (paneSide) {
            notifyAndroid('status', { status: 'CONNECTED', details: 'Sessão WhatsApp Web Conectada com Sucesso' });
            return true;
        }

        // Verifica erro
        const errMsg = checkForErrors();
        if (errMsg) {
            notifyAndroid('status', { status: 'ERROR', details: errMsg });
            return false;
        }

        // Verifica código de pareamento
        const code = scanPairingCodeOnScreen();
        if (code) {
            if (code !== currentPairingCode) {
                currentPairingCode = code;
                notifyAndroid('pairing_code', { code: code });
                notifyAndroid('status', { status: 'WAITING_PAIRING_CODE', details: 'Código ativo: ' + code });
                notifyAndroid('log', { tag: 'CODE_FOUND', msg: 'Código de pareamento detectado: ' + code });
            }
            return false;
        }

        // Verifica tela de QR Code ou link
        const qrCanvas = document.querySelector('canvas[aria-label*="QR"], [data-testid="qrcode"], [data-ref]');
        const phoneLink = findPhoneNumberLink();
        if (qrCanvas || phoneLink) {
            if (!isPairingInProgress && !currentPairingCode) {
                notifyAndroid('status', { status: 'WAITING_PAIRING_CODE', details: 'Pronto para parear por QR Code ou Número' });
            }
        }
        return false;
    }

    window.connectWithPhoneNumber = function(phoneNumber) {
        try {
            console.log("[WhatsBot] Solicitando conexão com número:", phoneNumber);
            notifyAndroid('log', { tag: 'PHONE_PAIR', msg: 'Iniciando pareamento para ' + phoneNumber });
            notifyAndroid('status', { status: 'CONNECTING', details: 'Iniciando pareamento para ' + phoneNumber + '...' });
            isPairingInProgress = true;

            const cleanDigits = (phoneNumber || "").replace(/\D/g, '');
            if (!cleanDigits || cleanDigits.length < 8) {
                notifyAndroid('status', { status: 'ERROR', details: 'Número muito curto ou inválido' });
                return "ERRO_NUMERO_INVALIDO";
            }

            // Trata país (Brasil 55 ou outro)
            let nationalDigits = cleanDigits;
            let countryDigits = "55";
            if (cleanDigits.startsWith("55") && cleanDigits.length >= 12) {
                countryDigits = "55";
                nationalDigits = cleanDigits.substring(2);
            } else if (cleanDigits.length === 10 || cleanDigits.length === 11) {
                countryDigits = "55";
                nationalDigits = cleanDigits;
            }

            // Se já estiver na tela de número de telefone
            if (isPhoneNumberScreen()) {
                notifyAndroid('status', { status: 'CONNECTING', details: 'Preenchendo número no WhatsApp Web...' });
                executeFillPhone(countryDigits, nationalDigits, cleanDigits);
                return "PREENCHENDO_TELA_EXISTENTE";
            }

            // Senão, clica no link para ir para a tela de telefone
            const link = findPhoneNumberLink();
            if (link) {
                notifyAndroid('status', { status: 'CONNECTING', details: 'Abrindo tela de número de telefone...' });
                simulateClick(link);

                let attempts = 0;
                const waitInterval = setInterval(() => {
                    attempts++;
                    if (isPhoneNumberScreen() || attempts > 10) {
                        clearInterval(waitInterval);
                        setTimeout(() => {
                            executeFillPhone(countryDigits, nationalDigits, cleanDigits);
                        }, 500);
                    }
                }, 400);

                return "CLICOU_LINK_ABRINDO_TELA";
            } else {
                // Tenta preenchimento direto caso inputs já existam
                executeFillPhone(countryDigits, nationalDigits, cleanDigits);
                return "TENTANDO_PREENCHIMENTO_DIRETO";
            }
        } catch (err) {
            console.error("[WhatsBot] Exceção em connectWithPhoneNumber:", err);
            notifyAndroid('status', { status: 'ERROR', details: 'Erro ao conectar: ' + err.message });
            return "ERRO: " + err.message;
        }
    };

    function executeFillPhone(countryDigits, nationalDigits, fullDigits) {
        try {
            const inputs = Array.from(document.querySelectorAll('input:not([type="hidden"])'));
            if (inputs.length === 0) {
                notifyAndroid('log', { tag: 'PHONE_PAIR', msg: 'Nenhum campo input encontrado na tela' });
                return;
            }

            // Procura o input principal de telefone
            let phoneInput = null;
            if (inputs.length === 1) {
                phoneInput = inputs[0];
            } else {
                // Se houver mais de um input, o segundo normalmente é o telefone e o primeiro é o país
                phoneInput = inputs.find(i => {
                    const ph = (i.placeholder || "").toLowerCase();
                    const aria = (i.getAttribute('aria-label') || "").toLowerCase();
                    return ph.includes("número") || ph.includes("phone") || aria.includes("número") || aria.includes("phone");
                }) || inputs[inputs.length - 1];

                // Se houver input de país
                const countryInput = inputs[0];
                if (countryInput && countryInput !== phoneInput) {
                    setReactInputValue(countryInput, countryDigits);
                }
            }

            if (phoneInput) {
                // Tenta preencher com o número nacional (DDD + telefone), que é o esperado quando o país já está selecionado
                setReactInputValue(phoneInput, nationalDigits);
                notifyAndroid('log', { tag: 'PHONE_PAIR', msg: 'Número preenchido: ' + nationalDigits });

                // Aguarda validação do React e clica em Avançar
                setTimeout(() => {
                    clickAdvanceButton(fullDigits, nationalDigits);
                }, 600);
            }
        } catch (e) {
            console.error("[WhatsBot] Erro ao preencher campos:", e);
        }
    }

    function clickAdvanceButton(fullDigits, nationalDigits) {
        let attempts = 0;
        const clickInterval = setInterval(() => {
            attempts++;
            const buttons = Array.from(document.querySelectorAll('button, div[role="button"]'));
            const advanceBtn = buttons.find(b => {
                const txt = (b.textContent || "").trim().toLowerCase();
                return txt === "avançar" || txt === "next" || txt === "conectar" || txt === "continuar" || txt.includes("avançar");
            });

            if (advanceBtn) {
                simulateClick(advanceBtn);
                notifyAndroid('log', { tag: 'PHONE_PAIR', msg: 'Botão Avançar clicado!' });
                notifyAndroid('status', { status: 'CONNECTING', details: 'Avançando... Aguardando código do WhatsApp...' });
                clearInterval(clickInterval);
                startPairingCodeDetectionLoop();
            } else if (attempts >= 8) {
                clearInterval(clickInterval);
                // Inicia a detecção de código de qualquer forma
                startPairingCodeDetectionLoop();
            }
        }, 400);
    }

    function startPairingCodeDetectionLoop() {
        let polls = 0;
        const codePoller = setInterval(() => {
            polls++;
            const code = scanPairingCodeOnScreen();
            if (code) {
                currentPairingCode = code;
                isPairingInProgress = false;
                notifyAndroid('pairing_code', { code: code });
                notifyAndroid('status', { status: 'WAITING_PAIRING_CODE', details: 'Código recebido: ' + code });
                clearInterval(codePoller);
                return;
            }

            const error = checkForErrors();
            if (error) {
                isPairingInProgress = false;
                notifyAndroid('status', { status: 'ERROR', details: error });
                clearInterval(codePoller);
                return;
            }

            if (polls >= 30) { // 15 segundos
                clearInterval(codePoller);
                isPairingInProgress = false;
                notifyAndroid('status', { status: 'WAITING_PAIRING_CODE', details: 'Verifique a tela do WhatsApp Web abaixo para ver o código.' });
            }
        }, 500);
    }

    window.sendWhatsAppMessage = function(text) {
        try {
            const composer = document.querySelector('footer div[contenteditable="true"], div[data-tab="10"]');
            if (!composer) return false;
            composer.focus();
            document.execCommand('insertText', false, text);
            composer.dispatchEvent(new Event('input', { bubbles: true }));

            setTimeout(() => {
                const sendBtn = document.querySelector('button span[data-icon="send"], [data-testid="send"], button[aria-label*="Enviar"]');
                if (sendBtn) {
                    const btn = sendBtn.closest('button') || sendBtn;
                    simulateClick(btn);
                } else {
                    composer.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                }
            }, 300);
            return true;
        } catch (e) {
            console.error("[WhatsBot] Erro ao enviar mensagem:", e);
            return false;
        }
    };

    async function extractAudioAsBase64(audioEl) {
        try {
            const src = audioEl.src || audioEl.currentSrc;
            if (!src) return null;
            const res = await fetch(src);
            const blob = await res.blob();
            return new Promise((resolve) => {
                const reader = new FileReader();
                reader.onloadend = () => {
                    const base64data = reader.result.split(',')[1];
                    resolve({ base64: base64data, type: blob.type || 'audio/ogg' });
                };
                reader.onerror = () => resolve(null);
                reader.readAsDataURL(blob);
            });
        } catch (err) {
            console.error("[WhatsBot] Falha ao extrair áudio:", err);
            return null;
        }
    }

    function scanIncomingMessages() {
        const msgRows = document.querySelectorAll('div[role="row"], div.message-in, div[data-id]');
        msgRows.forEach(async (row) => {
            try {
                if (row.classList.contains('message-out') || row.querySelector('.message-out')) {
                    return;
                }

                const msgId = row.getAttribute('data-id') || 
                              (row.textContent || "").substring(0, 30) + "_" + (row.offsetTop || 0);

                if (processedMsgIds.has(msgId)) return;

                const audioEl = row.querySelector('audio');
                const isVoiceNote = !!audioEl || 
                                    row.querySelector('[data-testid="audio-play"]') !== null ||
                                    (row.textContent || "").includes("Mensagem de voz") ||
                                    (row.textContent || "").includes("Áudio");

                const chatHeaderTitle = document.querySelector('header div[role="button"] span[dir="auto"], header span[title]');
                const contactName = chatHeaderTitle ? (chatHeaderTitle.textContent || "Contato") : "Contato";
                const contactId = contactName;

                if (isVoiceNote && audioEl) {
                    processedMsgIds.add(msgId);
                    notifyAndroid('log', { tag: 'AUDIO_DETECTED', msg: 'Áudio detectado de ' + contactName });
                    const audioData = await extractAudioAsBase64(audioEl);
                    if (audioData && audioData.base64) {
                        notifyAndroid('audio', {
                            id: msgId,
                            contactId: contactId,
                            senderName: contactName,
                            audioBase64: audioData.base64,
                            mimeType: audioData.type,
                            isGroup: false
                        });
                        return;
                    }
                }

                const textSpan = row.querySelector('span.selectable-text, span._ao3e, span[dir="ltr"]');
                if (textSpan && textSpan.textContent) {
                    const text = textSpan.textContent.trim();
                    if (text.length > 0) {
                        processedMsgIds.add(msgId);
                        notifyAndroid('text', {
                            id: msgId,
                            contactId: contactId,
                            senderName: contactName,
                            text: text,
                            isGroup: false
                        });
                    }
                }
            } catch (ex) {
                console.error("[WhatsBot] Erro ao varrer linha de mensagem:", ex);
            }
        });
    }

    let intervalId = null;
    window.__whatsBotStartPolling = function() {
        if (intervalId) clearInterval(intervalId);
        intervalId = setInterval(() => {
            checkLoginStatus();
            scanIncomingMessages();
        }, 1200);
    };

    window.__whatsBotStartPolling();

    // Observer de mutação
    const observer = new MutationObserver(() => {
        scanIncomingMessages();
        checkLoginStatus();
    });
    observer.observe(document.body, { childList: true, subtree: true });

    notifyAndroid('status', { status: 'CONNECTING', details: 'Motor WhatsApp Web injetado com sucesso' });
})();
""".trimIndent()
}

