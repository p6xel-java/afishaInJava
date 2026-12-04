(() => {
    'use strict';

    const tokenKey = 'accessToken';

    let refreshPromise = null;

    // ==============================
    // ОБРАБОТКА ОШИБОК API
    // ==============================

    class ApiError extends Error {

        constructor(message, status = 0, fieldErrors = {}) {
            super(message);

            this.name = 'ApiError';
            this.status = status;
            this.fieldErrors = fieldErrors;
        }
    }

    function networkError() {

        return new ApiError(
            'Не удалось подключиться к серверу. ' +
            'Проверьте подключение и попробуйте ещё раз.'
        );
    }

    async function createApiError(response, path) {

        let details = {};

        try {
            details = await response.json() || {};
        } catch (_) {
            // Сервер может вернуть ответ без JSON.
        }

        const status = response.status;

        const fieldErrors =
            details.fieldErrors &&
            typeof details.fieldErrors === 'object'
                ? details.fieldErrors
                : {};

        const messages = Object.values(fieldErrors)
            .filter(value => typeof value === 'string');

        let message;

        switch (status) {

            case 400:
                message = messages.length
                    ? messages.join('\n')
                    : 'Проверьте правильность введённых данных.';
                break;

            case 401:
                message = path === '/auth/login'
                    ? 'Неверный email или пароль.'
                    : 'Войдите в аккаунт повторно.';
                break;

            case 403:
                message = 'У вас недостаточно прав для выполнения этого действия.';
                break;

            case 404:
                message = 'Запрашиваемый ресурс не найден или больше недоступен.';
                break;

            case 409:
                message = path === '/auth/register'
                    ? 'Пользователь с таким email уже существует.'
                    : 'Не удалось выполнить действие из-за конфликта данных.';
                break;

            case 422:
                message = messages.length
                    ? messages.join('\n')
                    : 'Не удалось обработать введённые данные.';
                break;

            case 429:
                message = 'Слишком много запросов. Попробуйте немного позже.';
                break;

            case 500:
                message = 'Произошла внутренняя ошибка сервера. Попробуйте позже.';
                break;

            case 502:
            case 503:
            case 504:
                message = 'Сервис временно недоступен. Попробуйте позже.';
                break;

            default:
                message = status >= 500
                    ? 'Произошла ошибка на сервере. Попробуйте позже.'
                    : 'Не удалось выполнить запрос.';
        }

        console.warn('API error:', status, path);

        return new ApiError(
            message,
            status,
            fieldErrors
        );
    }

    // ==============================
    // РАБОТА С ТОКЕНОМ
    // ==============================

    function getToken() {
        return sessionStorage.getItem(tokenKey);
    }

    function setToken(token) {

        if (token) {
            sessionStorage.setItem(tokenKey, token);
        } else {
            sessionStorage.removeItem(tokenKey);
        }

        window.dispatchEvent(
            new Event('afisha-auth-changed')
        );
    }

    function isTokenExpired(token) {

        if (!token) {
            return true;
        }

        try {

            const encoded = token
                .split('.')[1]
                .replace(/-/g, '+')
                .replace(/_/g, '/');

            const payload = JSON.parse(atob(encoded));

            return !Number.isFinite(payload.exp) ||
                payload.exp * 1000 <= Date.now() + 30000;

        } catch (_) {
            return true;
        }
    }

    // ==============================
    // ОБНОВЛЕНИЕ ТОКЕНА
    // ==============================

    async function refreshToken() {

        if (refreshPromise) {
            return refreshPromise;
        }

        refreshPromise = (async () => {

            let response;

            try {

                response = await fetch('/api/v1/auth/refresh', {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: {
                        'X-Requested-With': 'XMLHttpRequest'
                    }
                });

            } catch (_) {
                throw networkError();
            }

            if (!response.ok) {

                if (
                    response.status === 401 ||
                    response.status === 403
                ) {
                    setToken(null);
                }

                throw await createApiError(
                    response,
                    '/auth/refresh'
                );
            }

            let data;

            try {
                data = await response.json();
            } catch (_) {
                throw new ApiError(
                    'Получен некорректный ответ сервера.',
                    502
                );
            }

            if (!data?.token) {
                throw new ApiError(
                    'Не удалось восстановить сессию.',
                    502
                );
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

        return isTokenExpired(token)
            ? refreshToken()
            : token;
    }

    // ==============================
    // REST API
    // ==============================

    async function api(
        path,
        { method = 'GET', body, auth = false } = {}
    ) {

        if (auth) {
            await getValidToken();
        }

        async function sendRequest() {

            const headers = {
                'Accept': 'application/json'
            };

            if (body !== undefined) {
                headers['Content-Type'] = 'application/json';
            }

            if (auth && getToken()) {
                headers.Authorization = `Bearer ${getToken()}`;
            }

            try {

                return await fetch('/api/v1' + path, {
                    method,
                    headers,
                    credentials: 'same-origin',

                    ...(body !== undefined
                        ? { body: JSON.stringify(body) }
                        : {})
                });

            } catch (_) {
                throw networkError();
            }
        }

        let response = await sendRequest();

        // Повторяем запрос после обновления токена.

        if (auth && response.status === 401) {

            await refreshToken();

            response = await sendRequest();
        }

        if (!response.ok) {

            if (auth && response.status === 401) {
                setToken(null);
            }

            throw await createApiError(response, path);
        }

        if (response.status === 204) {
            return null;
        }

        const raw = await response.text();

        if (!raw) {
            return null;
        }

        try {
            return JSON.parse(raw);
        } catch (_) {
            return raw;
        }
    }

    // ==============================
    // ВЫХОД ИЗ АККАУНТА
    // ==============================

    async function logout() {

        let response;

        try {

            response = await fetch('/api/v1/auth/logout', {
                method: 'POST',
                credentials: 'same-origin',
                headers: {
                    'X-Requested-With': 'XMLHttpRequest'
                }
            });

        } catch (_) {
            throw networkError();
        }

        if (!response.ok) {

            throw await createApiError(
                response,
                '/auth/logout'
            );
        }

        setToken(null);
    }

    window.AfishaAuth = {
        ApiError,
        getToken,
        setToken,
        refreshToken,
        getValidToken,
        api,
        logout
    };

})();