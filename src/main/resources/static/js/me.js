
(() => {
    'use strict';

    const $ = id => document.getElementById(id);

    let user = null;
    let settingsBusy = false;

    const setText = (id, value) => {
        $(id).textContent =
            value == null || value === ''
                ? '—'
                : String(value);
    };

    const isAdmin = () => user?.role === 'ROLE_ADMIN';




    async function api(
        path,
        { method = 'GET', body } = {}
    ) {
        return AfishaAuth.api(path, {
            method,
            body,
            auth: true
        });
    }



    function showTab(name) {

        if (!user) {
            return;
        }

        const allowedTabs = [
            'profile',
            'settings',
            'admin'
        ];

        if (!allowedTabs.includes(name)) {
            name = 'profile';
        }

        if (name === 'admin' && !isAdmin()) {
            name = 'profile';
        }

        $('profileSection').hidden =
            name !== 'profile';

        $('settingsSection').hidden =
            name !== 'settings';

        $('adminSection').hidden =
            name !== 'admin';

        document
            .querySelectorAll('button[data-tab]')
            .forEach(button => {

                const active =
                    button.dataset.tab === name;

                button.classList.toggle(
                    'active',
                    active
                );

                button.setAttribute(
                    'aria-pressed',
                    String(active)
                );
            });

        const hash = '#' + name;

        if (location.hash !== hash) {

            history.replaceState(
                null,
                '',
                location.pathname
                + location.search
                + hash
            );
        }
    }


    function getCurrentTab() {

        const tab = location.hash.slice(1);

        return tab || 'profile';
    }



    function renderProfile() {

        const fullName =
            [user.firstName, user.lastName]
                .filter(Boolean)
                .join(' ')
            || 'Пользователь';

        const initial =
            (user.firstName || user.email || 'А')
                .trim()
                .charAt(0)
                .toUpperCase();

        const roleName = isAdmin()
            ? 'Администратор'
            : 'Пользователь';



        setText('sideAvatar', initial);
        setText('sideName', fullName);
        setText('sideEmail', user.email);



        setText('profileAvatar', initial);
        setText('fullName', fullName);
        setText('primaryEmail', user.email);

        setText('firstName', user.firstName);
        setText('lastName', user.lastName);
        setText('email', user.email);
        setText('role', roleName);
        setText('rolePill', roleName);

        setText(
            'userId',
            user.id == null ? '—' : `#${user.id}`
        );



        $('editFirstName').value =
            user.firstName || '';

        $('editLastName').value =
            user.lastName || '';

        $('currentEmail').value =
            user.email || '';



        $('adminTab').hidden = !isAdmin();

        $('adminShortcut').hidden = !isAdmin();

        $('rolePill').classList.toggle(
            'is-admin',
            isAdmin()
        );



        $('loadingCard').hidden = true;
        $('errorCard').hidden = true;

        showTab(getCurrentTab());
    }


    async function loadProfile() {

        $('loadingCard').hidden = false;
        $('errorCard').hidden = true;

        $('profileSection').hidden = true;
        $('settingsSection').hidden = true;
        $('adminSection').hidden = true;

        try {

            user = await api('/users/me');

            renderProfile();

        } catch (error) {

            user = null;

            $('loadingCard').hidden = true;

            $('errorCard').hidden = false;

            $('errorText').textContent =
                error.message;

            $('retryBtn').hidden =
                error.status === 401
                || error.status === 403;
        }
    }



    function showSettingsMessage(
        prefix,
        type,
        message
    ) {

        const error = $(prefix + 'Error');

        const success = $(prefix + 'Success');

        error.hidden = type !== 'error';

        success.hidden = type !== 'success';

        error.textContent =
            type === 'error' ? message : '';

        success.textContent =
            type === 'success' ? message : '';
    }


    function clearSettingsMessage(prefix) {

        $(prefix + 'Error').hidden = true;

        $(prefix + 'Success').hidden = true;

        $(prefix + 'Error').textContent = '';

        $(prefix + 'Success').textContent = '';
    }


    function setSettingsBusy(busy) {

        settingsBusy = busy;

        document
            .querySelectorAll(
                '.profile-settings input, '
                + '.profile-settings button'
            )
            .forEach(element => {

                element.disabled = busy;
            });
    }



    async function updateProfile(event) {

        event.preventDefault();

        if (!user || settingsBusy) {
            return;
        }

        clearSettingsMessage('profile');

        const firstName =
            $('editFirstName').value.trim();

        const lastName =
            $('editLastName').value.trim();

        const body = {};



        if (
            firstName !== ''
            && firstName !== user.firstName
        ) {

            if (
                firstName.length < 2
                || firstName.length > 100
            ) {

                showSettingsMessage(
                    'profile',
                    'error',
                    'Имя должно содержать от 2 до 100 символов'
                );

                return;
            }

            body.firstName = firstName;
        }


        if (
            lastName !== ''
            && lastName !== user.lastName
        ) {

            if (
                lastName.length < 2
                || lastName.length > 100
            ) {

                showSettingsMessage(
                    'profile',
                    'error',
                    'Фамилия должна содержать от 2 до 100 символов'
                );

                return;
            }

            body.lastName = lastName;
        }



        if (Object.keys(body).length === 0) {

            $('editFirstName').value =
                user.firstName || '';

            $('editLastName').value =
                user.lastName || '';

            showSettingsMessage(
                'profile',
                'success',
                'Данные не были изменены'
            );

            return;
        }


        setSettingsBusy(true);

        const submit = event.currentTarget
            .querySelector('button[type="submit"]');

        submit.textContent = 'Сохраняем…';

        try {

            user = await api('/users/me', {
                method: 'PATCH',
                body
            });

            renderProfile();

            showSettingsMessage(
                'profile',
                'success',
                'Личные данные успешно обновлены'
            );

        } catch (error) {

            showSettingsMessage(
                'profile',
                'error',
                error.message
            );

        } finally {

            setSettingsBusy(false);

            submit.textContent =
                'Сохранить изменения';
        }
    }


    function resetProfileForm() {

        if (!user || settingsBusy) {
            return;
        }

        $('editFirstName').value =
            user.firstName || '';

        $('editLastName').value =
            user.lastName || '';

        clearSettingsMessage('profile');
    }



    async function changeEmail(event) {

        event.preventDefault();

        if (!user || settingsBusy) {
            return;
        }

        clearSettingsMessage('email');

        const newEmail =
            $('editEmail').value.trim();

        const currentPassword =
            $('emailPassword').value;


        if (!newEmail || !currentPassword) {

            showSettingsMessage(
                'email',
                'error',
                'Заполните все обязательные поля'
            );

            return;
        }


        if (newEmail === user.email) {

            showSettingsMessage(
                'email',
                'error',
                'Новый email совпадает с текущим'
            );

            return;
        }


        setSettingsBusy(true);

        const submit = event.currentTarget
            .querySelector('button[type="submit"]');

        submit.textContent = 'Сохраняем…';

        try {

            user = await api('/users/me/email', {

                method: 'PATCH',

                body: {
                    newEmail,
                    currentPassword
                }
            });



            $('changeEmailForm').reset();

            $('editEmail').value = '';

            $('emailPassword').value = '';



            renderProfile();

            showSettingsMessage(
                'email',
                'success',
                'Email успешно изменён'
            );

        } catch (error) {

            showSettingsMessage(
                'email',
                'error',
                error.message
            );

        } finally {

            $('emailPassword').value = '';

            setSettingsBusy(false);

            submit.textContent = 'Изменить email';
        }
    }

    async function changePassword(event) {

        event.preventDefault();

        if (!user || settingsBusy) {
            return;
        }

        clearSettingsMessage('password');

        const currentPassword =
            $('currentPassword').value;

        const newPassword =
            $('newPassword').value;

        const confirmPassword =
            $('confirmPassword').value;


        if (
            !currentPassword
            || !newPassword
            || !confirmPassword
        ) {

            showSettingsMessage(
                'password',
                'error',
                'Заполните все обязательные поля'
            );

            return;
        }



        if (
            newPassword.length < 8
            || newPassword.trim() === ''
        ) {

            showSettingsMessage(
                'password',
                'error',
                'Пароль должен содержать не менее 8 символов'
            );

            return;
        }



        if (
            new TextEncoder()
                .encode(newPassword).length > 72
        ) {

            showSettingsMessage(
                'password',
                'error',
                'Пароль не должен превышать 72 байта'
            );

            return;
        }



        if (newPassword !== confirmPassword) {

            showSettingsMessage(
                'password',
                'error',
                'Новые пароли не совпадают'
            );

            return;
        }


        setSettingsBusy(true);

        const submit = event.currentTarget
            .querySelector('button[type="submit"]');

        submit.textContent = 'Изменяем пароль…';

        try {

            await api('/users/me/password', {

                method: 'PATCH',

                body: {
                    currentPassword,
                    newPassword
                }
            });

        } catch (error) {

            $('currentPassword').value = '';

            showSettingsMessage(
                'password',
                'error',
                error.message
            );

            setSettingsBusy(false);

            submit.textContent = 'Изменить пароль';

            return;
        }


        $('changePasswordForm').reset();

        resetPasswordVisibility();

        showSettingsMessage(
            'password',
            'success',
            'Пароль успешно изменён'
        );



        try {

            await AfishaAuth.logout();

        } catch (error) {

            console.warn(
                'Не удалось очистить refresh-cookie',
                error
            );

        } finally {

            AfishaAuth.setToken(null);
        }


        alert(
            'Пароль успешно изменён. '
            + 'Войдите в аккаунт заново.'
        );

        location.replace('/');
    }

    function togglePassword(button) {

        const input = $(
            button.dataset.passwordToggle
        );

        const shouldShow =
            input.type === 'password';

        input.type = shouldShow
            ? 'text'
            : 'password';

        button.textContent = shouldShow
            ? 'Скрыть'
            : 'Показать';

        button.setAttribute(
            'aria-label',
            shouldShow
                ? 'Скрыть пароль'
                : 'Показать пароль'
        );

        button.setAttribute(
            'aria-pressed',
            String(shouldShow)
        );
    }


    function resetPasswordVisibility() {

        document
            .querySelectorAll('[data-password-toggle]')
            .forEach(button => {

                const input = $(
                    button.dataset.passwordToggle
                );

                input.type = 'password';

                button.textContent = 'Показать';

                button.setAttribute(
                    'aria-label',
                    'Показать пароль'
                );

                button.setAttribute(
                    'aria-pressed',
                    'false'
                );
            });
    }


    function localDateTimeNow() {

        const now = new Date();

        return new Date(
            now.getTime()
            - now.getTimezoneOffset() * 60000
        )
            .toISOString()
            .slice(0, 16);
    }


    function showFormMessage(type, message) {

        $('formError').hidden =
            type !== 'error';

        $('formSuccess').hidden =
            type !== 'success';

        $(
            type === 'error'
                ? 'formError'
                : 'formSuccess'
        ).textContent = message;
    }


    async function createEvent(event) {

        event.preventDefault();

        $('formError').hidden = true;

        $('formSuccess').hidden = true;


        if (!isAdmin()) {

            showFormMessage(
                'error',
                'У этого аккаунта нет прав администратора'
            );

            return;
        }


        const form = event.currentTarget;

        const formData = new FormData(form);

        const title = String(
            formData.get('title') || ''
        ).trim();

        const venue = String(
            formData.get('venue') || ''
        ).trim();

        const price = String(
            formData.get('price') || ''
        );

        const startDateTime = String(
            formData.get('startDateTime') || ''
        );


        if (
            !title
            || !venue
            || !startDateTime
            || price === ''
            || !Number.isFinite(Number(price))
            || Number(price) < 0
        ) {

            showFormMessage(
                'error',
                'Проверь обязательные поля и стоимость'
            );

            return;
        }


        const eventTime =
            new Date(startDateTime).getTime();

        if (
            !Number.isFinite(eventTime)
            || eventTime < Date.now()
        ) {

            showFormMessage(
                'error',
                'Укажи дату мероприятия в будущем'
            );

            return;
        }


        const submit = $('createSubmit');

        submit.disabled = true;

        submit.textContent = 'Публикуем…';

        try {

            const result = await api('/events', {

                method: 'POST',

                body: {

                    title,

                    description: String(
                        formData.get('description') || ''
                    ).trim(),

                    venue,

                    price,

                    startDateTime
                }
            });

            showFormMessage(
                'success',
                `Событие «${result?.title || title}» создано`
                + (result?.id ? ` (ID: ${result.id})` : '')
                + '! Оно доступно в каталоге.'
            );

            form.reset();

            form.elements.startDateTime.min =
                localDateTimeNow();

        } catch (error) {

            showFormMessage(
                'error',
                error.message
            );

        } finally {

            submit.disabled = false;

            submit.textContent =
                'Опубликовать событие ↗';
        }
    }


    async function logout() {

        if (settingsBusy) {
            return;
        }

        const button = $('logoutBtn');

        button.disabled = true;

        try {

            await AfishaAuth.logout();

            location.replace('/');

        } catch (error) {

            alert(error.message);

            button.disabled = false;
        }
    }

    document
        .querySelectorAll('button[data-tab]')
        .forEach(button => {

            button.addEventListener(
                'click',
                () => showTab(button.dataset.tab)
            );
        });


    $('editProfileBtn').addEventListener(
        'click',
        () => showTab('settings')
    );


    $('backToProfileBtn').addEventListener(
        'click',
        () => showTab('profile')
    );


    $('adminShortcut').addEventListener(
        'click',
        () => showTab('admin')
    );


    $('retryBtn').addEventListener(
        'click',
        loadProfile
    );


    $('editProfileForm').addEventListener(
        'submit',
        updateProfile
    );


    $('resetProfileBtn').addEventListener(
        'click',
        resetProfileForm
    );


    $('changeEmailForm').addEventListener(
        'submit',
        changeEmail
    );


    $('changePasswordForm').addEventListener(
        'submit',
        changePassword
    );


    $('createEventForm').addEventListener(
        'submit',
        createEvent
    );


    $('createEventForm')
        .elements.startDateTime.min =
        localDateTimeNow();


    $('logoutBtn').addEventListener(
        'click',
        logout
    );


    document
        .querySelectorAll('[data-password-toggle]')
        .forEach(button => {

            button.addEventListener(
                'click',
                () => togglePassword(button)
            );
        });


    window.addEventListener(
        'hashchange',
        () => {

            if (user) {
                showTab(getCurrentTab());
            }
        }
    );

    loadProfile();

})();
