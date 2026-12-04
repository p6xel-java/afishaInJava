
(() => {
    'use strict';

    const $ = id => document.getElementById(id);

    let token = AfishaAuth.getToken();
    let events = [];
    let visible = 9;
    let mode = 'login';

    let eventsLoading = false;
    let eventsLoadFailed = false;

    // ==============================
    // УТИЛИТЫ
    // ==============================

    const money = value => {
        if (value === null || value === undefined) {
            return 'Цена не указана';
        }

        return new Intl.NumberFormat('ru-RU', {
            style: 'currency',
            currency: 'RUB',
            maximumFractionDigits: 2
        }).format(Number(value));
    };

    const date = value => {
        if (!value) {
            return 'Дата уточняется';
        }

        return new Date(value).toLocaleString('ru-RU', {
            day: 'numeric',
            month: 'long',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    };

    const text = value => String(value ?? '')
        .replace(/<[^>]*>/g, ' ')
        .replace(/&nbsp;/gi, ' ')
        .replace(/&amp;/gi, '&')
        .replace(/&quot;/gi, '"')
        .replace(/&#39;/gi, "'")
        .replace(/\s+/g, ' ')
        .trim();

    const escapeHtml = value => String(value ?? '')
        .replace(/[&<>"']/g, char => ({
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            '"': '&quot;',
            "'": '&#39;'
        }[char]));

    // ==============================
    // УВЕДОМЛЕНИЯ И ОШИБКИ
    // ==============================

    function toast(message, type = 'info') {
        AfishaNotifications.show(message, type);
    }

    function getErrorMessage(error) {

        if (error instanceof AfishaAuth.ApiError) {
            return error.message;
        }

        return 'Не удалось выполнить действие. ' +
            'Попробуйте ещё раз.';
    }

    function showError(error, title) {

        console.error(title, error);

        AfishaNotifications.error(error, title);
    }

    function clearFormError() {

        $('formError').textContent = '';

        $('authForm')
            .querySelectorAll('[aria-invalid="true"]')
            .forEach(input => {
                input.removeAttribute('aria-invalid');
            });
    }

    function showFormError(error) {

        console.error('Ошибка авторизации:', error);

        clearFormError();

        $('formError').textContent =
            getErrorMessage(error);

        const fieldErrors = error.fieldErrors || {};

        Object.keys(fieldErrors).forEach(field => {

            const input = $('authForm')
                .elements.namedItem(field);

            if (input instanceof HTMLElement) {
                input.setAttribute(
                    'aria-invalid',
                    'true'
                );
            }
        });
    }

    // ==============================
    // REST API
    // ==============================

    async function api(
        path,
        { method = 'GET', body, auth = false } = {}
    ) {

        return AfishaAuth.api(path, {
            method,
            body,
            auth
        });
    }

    // ==============================
    // АВТОРИЗАЦИЯ
    // ==============================

    function authUI() {

        const logged = Boolean(token);

        $('authBtn').hidden = logged;
        $('registerBtn').hidden = logged;
        $('profileBtn').hidden = !logged;
        $('logoutBtn').hidden = !logged;

        $('who').textContent = logged
            ? 'Вы вошли'
            : '';
    }

    function openAuth(next = 'login') {

        mode = next;

        $('modalCover').hidden = false;

        $('authForm').reset();

        clearFormError();

        renderModal();
    }

    function renderModal() {

        const signup = mode === 'register';

        $('modalTitle').textContent = signup
            ? 'Создать аккаунт'
            : 'Войти';

        $('modalDesc').textContent = signup
            ? 'Создай аккаунт, чтобы покупать билеты.'
            : 'Войди, чтобы купить билет на событие.';

        $('nameFields').hidden = !signup;

        $('submitBtn').textContent = signup
            ? 'Зарегистрироваться'
            : 'Войти';

        $('modalSwitch').replaceChildren(
            document.createTextNode(
                signup
                    ? 'Уже есть аккаунт? '
                    : 'Впервые здесь? '
            )
        );

        const button = document.createElement('button');

        button.type = 'button';

        button.textContent = signup
            ? 'Войти'
            : 'Зарегистрироваться';

        button.addEventListener('click', () => {

            mode = signup
                ? 'login'
                : 'register';

            $('authForm').reset();

            clearFormError();

            renderModal();
        });

        $('modalSwitch').append(button);
    }

    // ==============================
    // КАРТОЧКИ МЕРОПРИЯТИЙ
    // ==============================

    function card(event, index) {

        const id = Number(event.id);

        const title = escapeHtml(
            text(event.title) || 'Без названия'
        );

        const venue = escapeHtml(
            text(event.venue) || 'Место уточняется'
        );

        const description = escapeHtml(
            text(event.description) ||
            'Описание появится позже.'
        );

        const startDateTime = event.startDateTime;

        const badge = startDateTime
            ? new Date(startDateTime).toLocaleDateString(
                'ru-RU',
                {
                    day: 'numeric',
                    month: 'short'
                }
            )
            : 'Дата уточняется';

        const cost = Number(event.price);

        const canBuy =
            Number.isFinite(id) &&
            id > 0 &&
            event.price != null &&
            Number.isFinite(cost) &&
            cost >= 0 &&
            Boolean(startDateTime) &&
            new Date(startDateTime) > new Date();

        const symbols = ['✳', '◈', '✦'];

        return `
            <article class="event-card">

                <div class="event-art">

                    <span class="event-date-badge">
                        ${escapeHtml(badge)}
                    </span>

                    <span
                        class="art-symbol"
                        aria-hidden="true"
                    >
                        ${symbols[index % symbols.length]}
                    </span>

                </div>

                <div class="event-content">

                    <span class="event-venue">
                        ${venue}
                    </span>

                    <h3>${title}</h3>

                    <p class="event-desc">
                        ${description}
                    </p>

                    <div class="event-bottom">

                        <div>

                            <span class="price-label">
                                ${escapeHtml(date(startDateTime))}
                            </span>

                            <span class="price">
                                ${escapeHtml(money(event.price))}
                            </span>

                        </div>

                        <button
                            class="btn btn-accent event-buy"
                            data-event-id="${id}"
                            ${canBuy
            ? ''
            : 'disabled title="Покупка недоступна"'}
                        >
                            Купить ↗
                        </button>

                    </div>

                </div>

            </article>
        `;
    }

    // ==============================
    // СОРТИРОВКА ПО ЦЕНЕ
    // ==============================

    function comparePrices(a, b, ascending = true) {

        const firstPrice = a.price == null
            ? NaN
            : Number(a.price);

        const secondPrice = b.price == null
            ? NaN
            : Number(b.price);

        const firstValid = Number.isFinite(firstPrice);
        const secondValid = Number.isFinite(secondPrice);

        // Мероприятия без указанной цены
        // всегда находятся в конце списка.

        if (!firstValid && !secondValid) {
            return 0;
        }

        if (!firstValid) {
            return 1;
        }

        if (!secondValid) {
            return -1;
        }

        return ascending
            ? firstPrice - secondPrice
            : secondPrice - firstPrice;
    }

    // ==============================
    // СОРТИРОВКА ПО ДАТЕ
    // ==============================

    function compareDates(a, b, ascending = true) {

        const firstDate = a.startDateTime
            ? new Date(a.startDateTime).getTime()
            : NaN;

        const secondDate = b.startDateTime
            ? new Date(b.startDateTime).getTime()
            : NaN;

        const firstValid = Number.isFinite(firstDate);
        const secondValid = Number.isFinite(secondDate);

        // Мероприятия без корректной даты
        // всегда находятся в конце списка.

        if (!firstValid && !secondValid) {
            return 0;
        }

        if (!firstValid) {
            return 1;
        }

        if (!secondValid) {
            return -1;
        }

        return ascending
            ? firstDate - secondDate
            : secondDate - firstDate;
    }

    // ==============================
    // ФИЛЬТРАЦИЯ И СОРТИРОВКА
    // ==============================

    function render() {

        // Не заменяем сообщение об ошибке загрузки
        // сообщением об отсутствии мероприятий.

        if (eventsLoading || eventsLoadFailed) {
            return;
        }

        $('status').classList.remove('status-error');

        const query = $('searchInput')
            .value
            .trim()
            .toLowerCase();

        const sort = $('sortSelect').value;

        const filtered = events.filter(event => {

            const searchable = (
                text(event.title) + ' ' +
                text(event.venue) + ' ' +
                text(event.description)
            ).toLowerCase();

            return searchable.includes(query);
        });

        filtered.sort((a, b) => {

            switch (sort) {

                case 'dateAsc':

                    return compareDates(a, b, true);

                case 'dateDesc':

                    return compareDates(a, b, false);

                case 'priceAsc':

                    return comparePrices(a, b, true)
                        || compareDates(a, b, true);

                case 'priceDesc':

                    return comparePrices(a, b, false)
                        || compareDates(a, b, true);

                case 'title':

                    return text(a.title).localeCompare(
                        text(b.title),
                        'ru'
                    );

                default:

                    return compareDates(a, b, true);
            }
        });

        $('eventGrid').innerHTML = filtered
            .slice(0, visible)
            .map(card)
            .join('');

        $('showMoreBtn').hidden =
            filtered.length <= visible;

        $('status').textContent = filtered.length
            ? `Найдено событий: ${filtered.length}`
            : 'События не найдены. Попробуйте изменить запрос.';
    }

    // ==============================
    // ЗАГРУЗКА МЕРОПРИЯТИЙ
    // ==============================

    async function load() {

        if (eventsLoading) {
            return;
        }

        eventsLoading = true;
        eventsLoadFailed = false;

        const status = $('status');
        const refreshButton = $('refreshBtn');

        const originalText = refreshButton.textContent;

        refreshButton.disabled = true;
        refreshButton.textContent = 'Загрузка…';

        status.classList.remove('status-error');

        status.textContent = 'Загружаем мероприятия…';

        $('eventGrid').replaceChildren();

        $('showMoreBtn').hidden = true;

        try {

            const data = await api('/events');

            if (!Array.isArray(data)) {

                throw new AfishaAuth.ApiError(
                    'Получен некорректный ответ сервера.'
                );
            }

            events = data;

            $('heroCount').textContent = data.length;

            visible = 9;

        } catch (error) {

            eventsLoadFailed = true;

            events = [];

            $('heroCount').textContent = '—';

            status.classList.add('status-error');

            status.textContent =
                'Не удалось загрузить мероприятия.\n' +
                getErrorMessage(error) +
                '\nНажмите «Обновить», чтобы повторить попытку.';

            $('eventGrid').replaceChildren();

            $('showMoreBtn').hidden = true;

            showError(
                error,
                'Ошибка загрузки мероприятий'
            );

        } finally {

            eventsLoading = false;

            refreshButton.disabled = false;

            refreshButton.textContent = originalText;

            if (!eventsLoadFailed) {
                render();
            }
        }
    }

    // ==============================
    // ПОКУПКА БИЛЕТОВ
    // ==============================

    const pendingPurchases = new Set();

    async function buy(id) {

        if (!Number.isInteger(id) || id <= 0) {

            toast(
                'Некорректный идентификатор мероприятия.',
                'error'
            );

            return;
        }

        if (!token) {

            openAuth();

            toast(
                'Чтобы купить билет, войдите в аккаунт.',
                'warning'
            );

            return;
        }

        if (pendingPurchases.has(id)) {
            return;
        }

        pendingPurchases.add(id);

        const button = document.querySelector(
            `[data-event-id="${id}"]`
        );

        const originalText = button?.textContent;

        let purchaseCompleted = false;

        if (button) {

            button.disabled = true;

            button.textContent = 'Создаём платёж…';
        }

        try {

            const result = await api(
                '/payments/intent',
                {
                    method: 'POST',
                    body: {
                        eventId: id
                    },
                    auth: true
                }
            );

            // Бесплатное мероприятие

            if (
                result?.tickerId != null &&
                result?.amontMinor === 0 &&
                result?.confirmationUrl == null
            ) {

                purchaseCompleted = true;

                AfishaNotifications.success(
                    'Билет успешно приобретён. ' +
                    'Проверьте личный кабинет и электронную почту.',
                    'Билет приобретён'
                );

                if (button) {
                    button.textContent = 'Билет получен ✓';
                }

                return;
            }

            // Платное мероприятие

            const url = result?.confirmationUrl;

            let paymentUrl;

            try {

                paymentUrl = new URL(url);

                if (paymentUrl.protocol !== 'https:') {
                    throw new Error();
                }

            } catch (_) {

                throw new AfishaAuth.ApiError(
                    'Не удалось получить корректную ссылку ' +
                    'для оплаты. Проверьте личный кабинет ' +
                    'перед повторной покупкой.'
                );
            }

            window.location.assign(paymentUrl.href);

            purchaseCompleted = true;

        } catch (error) {

            showError(
                error,
                'Не удалось купить билет'
            );

            if (error.status === 401) {

                token = AfishaAuth.getToken();

                authUI();

                if (!token) {
                    openAuth();
                }
            }

        } finally {

            pendingPurchases.delete(id);

            if (button && !purchaseCompleted) {

                button.disabled = false;

                button.textContent = originalText;
            }
        }
    }

    // ==============================
    // ЛИЧНЫЙ КАБИНЕТ
    // ==============================

    function openProfile() {

        if (!token) {

            openAuth();

            return;
        }

        window.location.assign('/me.html#profile');
    }

    // ==============================
    // ОБРАБОТЧИКИ СОБЫТИЙ
    // ==============================

    $('eventGrid').addEventListener('click', event => {

        const button = event.target.closest(
            '[data-event-id]'
        );

        if (button && !button.disabled) {

            buy(Number(button.dataset.eventId));
        }
    });

    $('authBtn').addEventListener('click', () => {

        openAuth();
    });

    $('registerBtn').addEventListener('click', () => {

        openAuth('register');
    });

    $('modalClose').addEventListener('click', () => {

        $('modalCover').hidden = true;
    });

    $('modalCover').addEventListener('click', event => {

        if (event.target === $('modalCover')) {

            $('modalCover').hidden = true;
        }
    });

    document.addEventListener('keydown', event => {

        if (event.key === 'Escape') {

            $('modalCover').hidden = true;
        }
    });

    // Убираем подсветку поля после его изменения.

    $('authForm').addEventListener('input', event => {

        if (event.target instanceof HTMLElement) {

            event.target.removeAttribute('aria-invalid');
        }
    });

    // ==============================
    // РЕГИСТРАЦИЯ И ВХОД
    // ==============================

    let authLoading = false;

    $('authForm').addEventListener(
        'submit',
        async event => {

            event.preventDefault();

            if (authLoading) {
                return;
            }

            authLoading = true;

            const form = event.currentTarget;
            const submit = $('submitBtn');
            const raw = new FormData(form);

            const currentMode = mode;

            let body = {
                email: raw.get('email'),
                password: raw.get('password')
            };

            if (currentMode === 'register') {

                body = {
                    ...body,
                    firstName: raw.get('firstName'),
                    lastName: raw.get('lastName')
                };
            }

            submit.disabled = true;

            submit.textContent = currentMode === 'register'
                ? 'Регистрация…'
                : 'Вход…';

            clearFormError();

            try {

                if (currentMode === 'register') {

                    await api('/auth/register', {
                        method: 'POST',
                        body
                    });

                    AfishaNotifications.success(
                        'Теперь вы можете войти в аккаунт.',
                        'Аккаунт успешно создан'
                    );

                    mode = 'login';

                    renderModal();

                    form.elements.password.value = '';

                } else {

                    const data = await api(
                        '/auth/login',
                        {
                            method: 'POST',
                            body
                        }
                    );

                    if (!data?.token) {

                        throw new AfishaAuth.ApiError(
                            'Не удалось получить токен авторизации.'
                        );
                    }

                    AfishaAuth.setToken(data.token);

                    token = AfishaAuth.getToken();

                    authUI();

                    $('modalCover').hidden = true;

                    AfishaNotifications.success(
                        'Вы успешно вошли в аккаунт.',
                        'Авторизация выполнена'
                    );
                }

            } catch (error) {

                showFormError(error);

            } finally {

                authLoading = false;

                submit.disabled = false;

                submit.textContent = mode === 'register'
                    ? 'Зарегистрироваться'
                    : 'Войти';
            }
        }
    );

    // ==============================
    // ВЫХОД ИЗ АККАУНТА
    // ==============================

    $('logoutBtn').addEventListener('click', async () => {

        const button = $('logoutBtn');

        const originalText = button.textContent;

        if (button.disabled) {
            return;
        }

        button.disabled = true;

        button.textContent = 'Выход…';

        try {

            await AfishaAuth.logout();

            token = null;

            authUI();

            AfishaNotifications.success(
                'Вы вышли из аккаунта.',
                'Сессия завершена'
            );

        } catch (error) {

            showError(
                error,
                'Не удалось выйти из аккаунта'
            );

        } finally {

            button.disabled = false;

            button.textContent = originalText;
        }
    });

    // ==============================
    // КНОПКА "МОЙ ПРОФИЛЬ"
    // ==============================

    $('profileBtn').addEventListener(
        'click',
        openProfile
    );

    // ==============================
    // ОСТАЛЬНЫЕ КНОПКИ
    // ==============================

    $('refreshBtn').addEventListener('click', load);

    $('showMoreBtn').addEventListener('click', () => {

        visible += 9;

        render();
    });

    $('searchInput').addEventListener('input', () => {

        visible = 9;

        render();
    });

    $('sortSelect').addEventListener('change', () => {

        visible = 9;

        render();
    });

    // ==============================
    // ИНИЦИАЛИЗАЦИЯ
    // ==============================

    window.addEventListener('afisha-auth-changed', () => {

        token = AfishaAuth.getToken();

        authUI();
    });

    authUI();

    AfishaAuth.getValidToken()
        .catch(error => {

            // Отсутствие активной сессии при открытии
            // главной страницы не является ошибкой.

            if (
                error.status !== 401 &&
                error.status !== 403
            ) {
                console.warn(
                    'Не удалось восстановить сессию:',
                    error
                );
            }
        })
        .finally(() => {

            token = AfishaAuth.getToken();

            authUI();
        });

    load();

})();
