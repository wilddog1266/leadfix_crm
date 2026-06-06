import { RefObject, useEffect } from "react";

export function useHorizontalWheelScroll(ref: RefObject<HTMLElement | null>) {
  useEffect(() => {
    const element = ref.current;
    if (!element) {
      return;
    }

    function handleWheel(event: WheelEvent) {
      if (!element || element.scrollWidth <= element.clientWidth) {
        return;
      }

      const rawDelta = Math.abs(event.deltaX) > Math.abs(event.deltaY) ? event.deltaX : event.deltaY;
      const delta = normalizeWheelDelta(rawDelta, event.deltaMode, element.clientWidth);
      if (delta === 0) {
        return;
      }

      const maxScrollLeft = element.scrollWidth - element.clientWidth;
      const canScrollLeft = element.scrollLeft > 0;
      const canScrollRight = element.scrollLeft < maxScrollLeft - 1;
      const canContinue = delta < 0 ? canScrollLeft : canScrollRight;

      if (!canContinue) {
        return;
      }

      event.preventDefault();
      element.scrollLeft += delta;
    }

    element.addEventListener("wheel", handleWheel, { passive: false });

    return () => {
      element.removeEventListener("wheel", handleWheel);
    };
  }, [ref]);
}

function normalizeWheelDelta(delta: number, deltaMode: number, pageSize: number) {
  if (deltaMode === WheelEvent.DOM_DELTA_LINE) {
    return delta * 16;
  }
  if (deltaMode === WheelEvent.DOM_DELTA_PAGE) {
    return delta * pageSize;
  }
  return delta;
}
