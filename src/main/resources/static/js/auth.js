(() => {
    'use strict';

    const tokenKey = 'accessToken';
    let refreshPromise = null;

    function getToken() {
        return sessionStorage.getItem(tokenKey);
    }

    function setToken(token) {
        if (token) {
            sessionStorage.setItem(tokenKey, token);
        } else {
            sessionStorage.removeItem(tokenKey);
        }
        window.dispatchEvent(new Event('afisha-auth-changed'));
    }

    function isTokenExpired(token) {
        if (!token) return true;
        try {
            const encoded = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
            const payload = JSON.parse(atob(encoded));
            return !Number.isFinite(payload.exp) || payload.exp * 1000 <= Date.now() + 30000;
        } catch (_) {
            return true;
        }
    }

    async function refreshToken() {
        if (refreshPromise) return refreshPromise;

        refreshPromise = (async () => {
            let response;
            try {
                response = await fetch('/api/v1/auth/refresh', {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: { 'X-Requested-With': 'XMLHttpRequest' }
                });
            } catch (_) {
                throw new Error('Не удалось подключиться к серверу. Проверьте, запущен ли backend.');
            }

            if (!response.ok) {
                if (response.status === 401 || response.status === 403) setToken(null);
                const error = new Error('Требуется повторная авторизация');
                error.status = response.status;
                throw error;
            }

            const data = await response.json();
            if (!data || !data.token) {
                throw new Error('Сервер не вернул токен авторизации');
            }
            setToken(data.token);
            return data.token;
        })();

        try {
            return await refreshPromise;
        } finally {
            refreshPromise = null;
        }
    }

    async function getValidToken() {
        const token = getToken();
        return isTokenExpired(token) ? refreshToken() : token;
    }

    async function api(path, { method = 'GET', body, auth = false } = {}) {
        if (auth) await getValidToken();

        async function sendRequest() {
            const headers = {};
            if (body !== undefined) headers['Content-Type'] = 'application/json';
            if (auth && getToken()) headers.Authorization = `Bearer ${getToken()}`;
            return fetch('/api/v1' + path, {
                method,
                headers,
                credentials: 'same-origin',
                ...(body !== undefined ? { body: JSON.stringify(body) } : {})
            });
        }

        let response;
        try {
            response = await sendRequest();
            if (auth && response.status === 401) {
                await refreshToken();
                response = await sendRequest();
            }
        } catch (error) {
            if (error.status) throw error;
            throw new Error('Не удалось подключиться к серверу. Проверьте, запущен ли backend.');
        }

        if (!response.ok) {
            let details = {};
            try { details = await response.json(); } catch (_) { /* Ответ без JSON */ }
            const fields = details?.fieldErrors ? Object.values(details.fieldErrors).join('; ') : '';
            const error = new Error(fields || details?.message || (
                response.status === 401 || response.status === 403
                    ? 'Требуется авторизация'
                    : `Ошибка сервера: ${response.status}`
            ));
            error.status = response.status;
            throw error;
        }

        if (response.status === 204) return null;
        const raw = await response.text();
        if (!raw) return null;
        try { return JSON.parse(raw); } catch (_) { return raw; }
    }

    async function logout() {
        let response;
        try {
            response = await fetch('/api/v1/auth/logout', {
                method: 'POST',
                credentials: 'same-origin',
                headers: { 'X-Requested-With': 'XMLHttpRequest' }
            });
        } catch (_) {
            throw new Error('Не удалось связаться с сервером для выхода из аккаунта');
        }
        if (!response.ok) {
            const error = new Error('Не удалось завершить сессию');
            error.status = response.status;
            throw error;
        }
        setToken(null);
    }

    window.AfishaAuth = { getToken, setToken, refreshToken, getValidToken, api, logout };
})();
