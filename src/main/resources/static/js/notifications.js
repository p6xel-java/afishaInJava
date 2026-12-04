(() => {
    'use strict';

    const icons = {
        success: '✓',
        error: '×',
        warning: '!',
        info: 'i'
    };

    const titles = {
        success: 'Успешно',
        error: 'Произошла ошибка',
        warning: 'Внимание',
        info: 'Информация'
    };

    function show(
        message,
        type = 'info',
        title = titles[type]
    ) {

        if (!Object.hasOwn(icons, type)) {
            type = 'info';
        }

        let container = document.getElementById(
            'notificationContainer'
        );

        if (!container) {

            container = document.createElement('div');
            container.id = 'notificationContainer';
            container.className = 'notification-container';

            document.body.appendChild(container);
        }

        const notification = document.createElement('div');

        notification.className =
            `notification notification-${type}`;

        notification.setAttribute(
            'role',
            type === 'error' ? 'alert' : 'status'
        );

        const icon = document.createElement('span');

        icon.className = 'notification-icon';
        icon.textContent = icons[type];
        icon.setAttribute('aria-hidden', 'true');

        const content = document.createElement('div');

        content.className = 'notification-content';

        const heading = document.createElement('strong');

        heading.className = 'notification-title';
        heading.textContent = title || titles[type];

        const description = document.createElement('p');

        description.className = 'notification-message';
        description.textContent = String(message);

        const closeButton = document.createElement('button');

        closeButton.type = 'button';
        closeButton.className = 'notification-close';
        closeButton.textContent = '×';

        closeButton.setAttribute(
            'aria-label',
            'Закрыть уведомление'
        );

        let timer;

        function close() {

            clearTimeout(timer);

            notification.classList.add(
                'notification-hidden'
            );

            setTimeout(() => {
                notification.remove();
            }, 250);
        }

        closeButton.addEventListener('click', close);

        content.append(heading, description);

        notification.append(
            icon,
            content,
            closeButton
        );

        container.appendChild(notification);

        // Ошибки остаются на экране до закрытия.
        // Остальные уведомления исчезают через 5 секунд.

        if (type !== 'error') {
            timer = setTimeout(close, 5000);
        }

        return notification;
    }

    function error(error, title = 'Произошла ошибка') {

        const message = error instanceof AfishaAuth.ApiError
            ? error.message
            : 'Не удалось выполнить действие. Попробуйте ещё раз.';

        return show(message, 'error', title);
    }

    window.AfishaNotifications = {

        show,

        success(message, title) {
            return show(message, 'success', title);
        },

        error,

        warning(message, title) {
            return show(message, 'warning', title);
        },

        info(message, title) {
            return show(message, 'info', title);
        }
    };

})();