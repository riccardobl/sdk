// The bundled Initializer owns validation, project options and ZIP generation.
(() => {
    const style = document.createElement('style');
    style.textContent = `
        html.embedded { background: #101014 !important; color-scheme: dark; }
        html.embedded main { padding: 16px 32px 16px 16px !important; box-sizing: border-box; width: 100%; }
        #project-form button[type=submit], .success-message { display: none !important; }
    `;
    document.head.append(style);
    let request = 0;
    let active = false;
    let reading = false;
    let submitting = false;
    let previous;
    const signal = value => { window.status = 'jme:' + value; };
    const button = () => document.querySelector('#project-form button[type=submit]');
    const state = () => {
        if (document.querySelector('.startup-error')) {
            signal('failed');
            return;
        }
        const submit = button();
        const field = document.getElementById('game-name');
        if (!submit || !field || reading) return;
        if (active) {
            if (!submit.disabled && document.querySelector('.error-message')) {
                active = false;
                signal('error');
            }
            return;
        }
        const name = !submit.disabled && submit.form.checkValidity()
            && document.querySelector('.platform-main input:checked')
            ? field.value.replace(/[^A-Za-z0-9_-]/g, '') : '';
        if (name !== previous) {
            previous = name;
            signal('form:' + name);
        }
    };
    new MutationObserver(state).observe(document.body, {
        subtree: true, childList: true, characterData: true, attributes: true, attributeFilter: ['disabled']
    });
    document.addEventListener('input', () => queueMicrotask(state), true);
    document.addEventListener('change', () => queueMicrotask(state), true);
    document.addEventListener('submit', event => {
        if (!submitting) {
            event.preventDefault();
            event.stopImmediatePropagation();
        }
    }, true);
    window.jmeFinish = () => {
        const submit = button();
        if (active || !submit || submit.disabled || !submit.form.reportValidity()) return false;
        active = submitting = true;
        request++;
        try { submit.click(); } finally { submitting = false; }
        return true;
    };
    window.jmeReset = () => {
        request++;
        active = reading = false;
        previous = undefined;
        state();
    };

    // Retain the Blob until FileReader has taken ownership. WebKit may revoke the URL immediately.
    const projects = new Map();
    const create = URL.createObjectURL.bind(URL);
    const revoke = URL.revokeObjectURL.bind(URL);
    URL.createObjectURL = blob => {
        const url = create(blob);
        if (active && blob instanceof Blob) projects.set(url, blob);
        return url;
    };
    URL.revokeObjectURL = url => {
        projects.delete(url);
        revoke(url);
    };
    document.addEventListener('click', event => {
        const link = event.target.closest('a[href]');
        if (!link || !link.download || !link.download.endsWith('.zip')) return;
        event.preventDefault();
        if (!active || !projects.has(link.href)) return;
        const current = request;
        reading = true;
        try {
            const blob = projects.get(link.href);
            if (blob.size > 32 * 1024 * 1024) throw new Error('Project too large');
            const reader = new FileReader();
            reader.onload = () => {
                if (current !== request) return;
                window.jmeProjectName = link.download.slice(0, -4);
                window.jmeProjectData = reader.result.split(',')[1];
                signal('ready');
            };
            reader.onerror = () => { if (current === request) signal('error'); };
            reader.readAsDataURL(blob);
        } catch {
            signal('error');
        }
    }, true);
    state();
})();
