const frames = [...document.querySelectorAll(".frames button")],
  photos = [...document.querySelectorAll(".photos img")];
let current = 0;
function select(i) {
  current = i;
  frames.forEach((f, j) => {
    f.setAttribute("aria-pressed", String(i === j));
    photos[j].classList.toggle("hidden", i !== j);
  });
  document.querySelector(".shot img").src = photos[i].src;
}
frames.forEach((f, i) => (f.onclick = () => select(i)));
document
  .querySelectorAll(".swap")
  .forEach((b) => (b.onclick = () => select(1 - current)));
const stage = document.querySelector(".stage");
if ("IntersectionObserver" in window) {
  const observer = new IntersectionObserver(
    (entries) =>
      entries.forEach((e) => {
        if (e.isIntersecting) stage.dataset.step = e.target.dataset.step;
      }),
    { rootMargin: "-45% 0px -30%" },
  );
  document.querySelectorAll("article").forEach((el, i) => {
    el.dataset.step = i;
    observer.observe(el);
  });
}
