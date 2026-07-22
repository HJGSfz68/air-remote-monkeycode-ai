const downloadLinks = document.querySelectorAll('a[download]');

downloadLinks.forEach((link) => {
  link.addEventListener('click', () => {
    link.dataset.started = 'true';
  });
});

const sections = document.querySelectorAll('section[id]');
const navLinks = document.querySelectorAll('nav a');

const observer = new IntersectionObserver((entries) => {
  entries.forEach((entry) => {
    if (!entry.isIntersecting) return;
    navLinks.forEach((link) => {
      link.toggleAttribute('aria-current', link.getAttribute('href') === `#${entry.target.id}`);
    });
  });
}, { rootMargin: '-25% 0px -65%' });

sections.forEach((section) => observer.observe(section));
