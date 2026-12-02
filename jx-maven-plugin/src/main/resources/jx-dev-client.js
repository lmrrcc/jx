(() => {
  const initial = __JX_INITIAL_STATUS__;
  let version = initial.version;
  let session = initial.session;
  let resources = initial.resources;
  let reload = initial.reload;
  let receiving = false;
  let applying = false;
  let checkpoint;
  let failedUpdate = false;
  let updateFailure = '';
  let pending;
  let textRevision = 0;
  let textValues = new Map();
  const textListeners = new Map();
  const hot = { enabled: true, defer: false, initialized: false, boot };
  hot.text = { component: TextSlot };
  globalThis.__JX_HOT__ = hot;

  function TextSlot({ id, fallback }) {
    const React = globalThis.__JX_VENDOR__.React;
    const subscribe = React.useCallback(listener => {
      let listeners = textListeners.get(id);
      if (!listeners) textListeners.set(id, listeners = new Set());
      listeners.add(listener);
      return () => { listeners.delete(listener); if (!listeners.size) textListeners.delete(id); };
    }, [id]);
    return React.useSyncExternalStore(subscribe, () => textValues.get(id) ?? fallback, () => fallback);
  }
  function textData(next) {
    const data = next.text;
    if (!data || data.generation !== next.version) return null;
    if (!Number.isSafeInteger(data.revision) || data.revision < 0 || !Array.isArray(data.entries) || data.entries.length > 4096)
      throw new Error('Invalid JX text revision');
    const values = new Map();
    let characters = 0;
    for (const entry of data.entries) {
      if (!entry || typeof entry.id !== 'string' || !/^[a-f0-9]{64}:[0-9]{1,6}$/.test(entry.id)
          || typeof entry.value !== 'string' || values.has(entry.id)) throw new Error('Invalid JX text slot');
      characters += entry.value.length;
      if (characters > 65536) throw new Error('JX text payload exceeds limit');
      values.set(entry.id, entry.value);
    }
    return { revision: data.revision, values };
  }
  function resetText(next) {
    const data = textData(next);
    textValues = data?.values || new Map(); textRevision = data?.revision || 0;
  }
  resetText(initial);

  function drain() {
    if (pending && !receiving && !applying) {
      const next = pending; pending = undefined;
      queueMicrotask(() => receive(next).catch(() => {}));
    }
  }

  function notice(message) {
    let element = document.getElementById('__jx_dev_notice');
    if (!message) { if (element) element.remove(); return; }
    if (!document.body) { document.addEventListener('DOMContentLoaded', () => notice(message), { once: true }); return; }
    if (!element) {
      element = document.createElement('div'); element.id = '__jx_dev_notice'; element.setAttribute('role', 'alert');
      element.style.cssText = 'position:fixed;inset:0 0 auto;background:#8b1020;color:white;padding:12px;z-index:2147483647;font:15px system-ui;white-space:pre-wrap';
      document.body.appendChild(element);
    }
    element.textContent = message;
  }

  function focused() {
    const element = document.activeElement;
    if (!element || element === document.body) return null;
    const peers = Array.from(document.querySelectorAll(element.tagName));
    return { id: element.id, name: element.getAttribute('name'), tag: element.tagName,
      index: peers.indexOf(element), start: element.selectionStart, end: element.selectionEnd,
      direction: element.selectionDirection, scrollX, scrollY };
  }

  function restoreFocus(previous) {
    if (!previous) return;
    let element = previous.id ? document.getElementById(previous.id) : null;
    if (!element && previous.name) element = Array.from(document.getElementsByName(previous.name)).find(item => item.tagName === previous.tag);
    if (!element) element = document.querySelectorAll(previous.tag)[previous.index];
    if (element && typeof element.focus === 'function') {
      element.focus({ preventScroll: true });
      if (previous.start != null && typeof element.setSelectionRange === 'function') {
        try { element.setSelectionRange(previous.start, previous.end, previous.direction); } catch (_) { /* Non-text input. */ }
      }
    }
    scrollTo(previous.scrollX, previous.scrollY);
  }

  async function boot(main, next = initial, preflightClasses) {
    if (applying) throw new Error('A JX update is already being applied');
    applying = true;
    hot.initialized = true;
    let teardownStarted = false;
    const previousFocus = focused();
    const started = performance.now();
    try {
      hot.notices = [];
      if (!failedUpdate && typeof hot.capture === 'function') checkpoint = hot.capture();
      if (checkpoint?.classes !== undefined) {
        if (!Array.isArray(checkpoint.classes)) throw new Error('Invalid class checkpoint list');
        if (checkpoint.classes.length) {
          if (typeof preflightClasses !== 'function') throw new Error('Missing candidate class checkpoint registry');
          if (preflightClasses(checkpoint) !== undefined)
            throw new Error('Candidate class checkpoint preflight must complete synchronously');
        }
      }
      if (typeof hot.dispose === 'function') { teardownStarted = true; hot.dispose(); }
      if (checkpoint != null && typeof hot.restore === 'function') hot.restore(checkpoint);
      resetText(next);
      main([]);
      if (typeof hot.ready === 'function') {
        let timeout;
        try {
          await Promise.race([hot.ready(), new Promise((_, reject) => { timeout = setTimeout(() => reject(new Error('JX render did not commit after update')), 10_000); })]);
        } finally { clearTimeout(timeout); }
      }
      await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
      restoreFocus(previousFocus);
      failedUpdate = false;
      updateFailure = '';
      checkpoint = undefined;
      notice(hot.notices?.length ? 'JX update: ' + hot.notices.join('\n') : '');
      window.dispatchEvent(new CustomEvent('jx:hot-update', { detail: { ...next, restoreMs: performance.now() - started } }));
    } catch (failure) {
      failedUpdate = failedUpdate || teardownStarted;
      notice('JX hot update failed. Your previous state checkpoint is retained. Fix the code and save.\n' + String(failure));
      window.dispatchEvent(new CustomEvent('jx:hot-error', { detail: String(failure) }));
      throw failure;
    } finally { applying = false; drain(); }
  }

  async function update(next) {
    hot.defer = true;
    let module;
    try {
      globalThis.__JX_BUNDLE__ = undefined;
      // A removable classic script avoids the permanent native ESM module cache for each Java generation.
      await new Promise((resolve, reject) => {
        const script = document.createElement('script');
        const timeout = setTimeout(() => { script.remove(); reject(new Error('JX bundle download timed out')); }, 30_000);
        script.src = '/application.js?jx-session=' + encodeURIComponent(next.session) + '&jx-version=' + next.version;
        script.onload = () => { clearTimeout(timeout); script.remove(); resolve(); };
        script.onerror = () => { clearTimeout(timeout); script.remove(); reject(new Error('Cannot load rebuilt Java browser bundle')); };
        document.head.appendChild(script);
      });
      module = globalThis.__JX_BUNDLE__;
      if (typeof module?.main !== 'function') throw new Error('Development bundle does not export main; restart the JX dev goal');
      if (module.hotRuntimeVersion !== hot.version) throw new Error('Incompatible JX hot runtime; load a fresh development page');
    } finally { hot.defer = false; }
    await boot(module.main, next, module.preflightClasses);
    await styles(next);
    version = next.version; session = next.session;
  }

  async function styles(next) {
    const replacements = [];
    try {
      await Promise.all(Array.from(document.querySelectorAll('link[rel="stylesheet"][href]')).map(async old => {
        const url = new URL(old.href);
        if (url.origin !== location.origin) return;
        const original = old.dataset.jxStylesheet || url.pathname;
        if (next.resources > 0) url.pathname = '/__jx_dev/resources/' + next.resources + original;
        url.searchParams.set('jx-version', next.session + ':' + next.version + ':' + next.resources);
        const link = old.cloneNode();
        link.dataset.jxStylesheet = original;
        const media = old.media;
        link.media = 'not all';
        link.href = url.href;
        replacements.push({ old, link, media });
        await new Promise((resolve, reject) => {
          const timeout = setTimeout(() => { cleanup(); reject(new Error('Stylesheet download timed out')); }, 10_000);
          function cleanup() { clearTimeout(timeout); link.onload = null; link.onerror = null; }
          link.onload = () => { cleanup(); resolve(); };
          link.onerror = () => { cleanup(); reject(new Error('Cannot load stylesheet ' + url.pathname)); };
          old.after(link);
        });
        function validate(sheet) {
          if (!sheet) throw new Error('Cannot load imported stylesheet');
          for (const rule of sheet.cssRules) if (rule.type === CSSRule.IMPORT_RULE) {
            // External stylesheets retain the browser's CORS rules.
            if (new URL(rule.href, sheet.href).origin === location.origin) validate(rule.styleSheet);
          }
        }
        validate(link.sheet);
      }));
      for (const { old, link, media } of replacements) { link.media = media; old.remove(); }
      resources = next.resources;
    } catch (failure) {
      for (const { link } of replacements) link.remove();
      throw failure;
    }
  }

  async function receive(next) {
    if (next.session === session && (next.version < version || next.resources < resources
        || next.version === version && (next.text?.revision || 0) < textRevision)) return;
    if (receiving || applying) {
      if (!pending || next.session !== pending.session || newer(next, pending)) pending = next;
      return;
    }
    receiving = true;
    try {
      if (next.state === 'ready' && (document.body?.hasAttribute('data-jx-waiting')
          || next.reload !== reload || next.session !== session)) {
        location.replace(location.href); return;
      }
      if (next.state === 'failed') notice('JX build failed. The current application is still running. See .jx diagnostics in the IDE or Maven console.');
      else if (next.state === 'ready' && next.version !== version) {
        try { await update(next); }
        catch (failure) {
          version = next.version; session = next.session;
          updateFailure = 'JX hot update failed. Fix the code and save to retry.\n' + String(failure);
          notice(updateFailure);
        }
      } else if (next.state === 'ready' && next.resources !== resources) {
        const started = performance.now();
        try {
          await styles(next);
          await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
          notice(updateFailure);
          window.dispatchEvent(new CustomEvent('jx:resource-update', { detail: { ...next, visibleMs: performance.now() - started } }));
        } catch (failure) {
          resources = next.resources;
          notice('JX resource update failed. Previous styles retained. Fix the resources and save.\n' + String(failure));
        }
      }
      if (next.state === 'ready' && next.version === version && !updateFailure && next.text?.revision > textRevision) {
        const data = textData(next);
        if (data) {
          const started = performance.now();
          const previous = textValues;
          globalThis.__JX_VENDOR__.ReactDOMCore.flushSync(() => {
            textValues = data.values;
            for (const [id, listeners] of textListeners) if (previous.get(id) !== textValues.get(id))
              for (const listener of listeners) listener();
          });
          textRevision = data.revision;
          await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
          notice('');
          window.dispatchEvent(new CustomEvent('jx:text-update', { detail: { version, session, revision: textRevision, visibleMs: performance.now() - started } }));
        }
      }
    } finally { receiving = false; drain(); }
  }

  function newer(next, previous) {
    for (const [a, b] of [[next.version, previous.version], [next.resources, previous.resources],
        [next.reload, previous.reload], [next.text?.revision || 0, previous.text?.revision || 0]]) {
      if (a !== b) return a > b;
    }
    return true;
  }

  async function check() {
    if (stopped) return;
    const owner = transportGeneration;
    const controller = new AbortController();
    pollController = controller;
    const timeout = setTimeout(() => controller.abort(), 3_000);
    try {
      const response = await fetch('/__jx_dev/version', { cache: 'no-store', signal: controller.signal });
      if (!response.ok) throw new Error('Development server unavailable');
      const next = await response.json();
      if (!stopped && owner === transportGeneration) await receive(next);
    } catch (_) { /* Keep the application usable while offline or while the dev server restarts. */ }
    finally { clearTimeout(timeout); if (pollController === controller) pollController = undefined; }
    if (!stopped && owner === transportGeneration) pollTimer = setTimeout(check, 1_000);
  }

  let events, reconnectTimer, pollTimer, pollController;
  let stopped = false, reconnectDelay = 50, transportGeneration = 0;
  function connectEvents() {
    if (stopped || events) return;
    const source = new EventSource('/__jx_dev/events');
    events = source;
    source.onopen = () => { if (events === source) reconnectDelay = 50; };
    source.onmessage = event => {
      if (events !== source || stopped) return;
      try { receive(JSON.parse(event.data)).catch(() => {}); } catch (_) { /* Polling recovers. */ }
    };
    source.onerror = () => {
      if (events !== source || stopped) return;
      // The server rotates bounded streams. Avoid the browser's multi-second default
      // retry gap, while retaining one timer and backing off when the server is absent.
      source.close(); events = undefined;
      const delay = reconnectDelay;
      reconnectDelay = Math.min(5_000, Math.max(250, reconnectDelay * 2));
      reconnectTimer = setTimeout(() => { reconnectTimer = undefined; connectEvents(); }, delay);
    };
  }
  window.addEventListener('pagehide', () => {
    stopped = true; transportGeneration++;
    clearTimeout(reconnectTimer); clearTimeout(pollTimer);
    pollController?.abort(); events?.close(); events = undefined;
  });
  window.addEventListener('pageshow', event => {
    if (!event.persisted) return;
    stopped = false; reconnectDelay = 50;
    connectEvents(); check();
  });
  connectEvents();
  check();
})();
