document.addEventListener('DOMContentLoaded', () => {
    const sidebar = document.getElementById('ftSidebar');
    const toggleBtn = document.getElementById('ftSidebarToggle');
    const backdrop = document.getElementById('ftSidebarBackdrop');

    if (toggleBtn && sidebar) {
        toggleBtn.addEventListener('click', () => {
            if (window.innerWidth < 992) {
                sidebar.classList.toggle('mobile-open');
                if (backdrop) backdrop.classList.toggle('show');
            } else {
                sidebar.classList.toggle('collapsed');
            }
        });
    }

    if (backdrop && sidebar) {
        backdrop.addEventListener('click', () => {
            sidebar.classList.remove('mobile-open');
            backdrop.classList.remove('show');
        });
    }
});
