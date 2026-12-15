import { createSignal, For, onSettled } from "solid-js";
import { materialIcons, materialViewBox, type MaterialIconName } from "./icons";

type ThemePreference = "system" | "light" | "dark";

type Option = {
  readonly value: ThemePreference;
  readonly label: string;
  readonly icon: MaterialIconName;
};

const STORAGE_KEY = "faharis-theme";

const options: readonly Option[] = [
  { value: "system", label: "System", icon: "brightness_auto" },
  { value: "light", label: "Light", icon: "light_mode" },
  { value: "dark", label: "Dark", icon: "dark_mode" },
];

/** The preference the page was loaded with, as set by the inline script in the head. */
function currentPreference(): ThemePreference {
  const theme = document.documentElement.dataset.theme;
  return theme === "light" || theme === "dark" ? theme : "system";
}

function applyPreference(preference: ThemePreference): void {
  const root = document.documentElement;
  if (preference === "system") {
    delete root.dataset.theme;
  } else {
    root.dataset.theme = preference;
  }
  try {
    if (preference === "system") {
      localStorage.removeItem(STORAGE_KEY);
    } else {
      localStorage.setItem(STORAGE_KEY, preference);
    }
  } catch {
    // Storage can be unavailable (private mode); the choice then lasts for this page only.
  }
}

/**
 * System / Light / Dark segmented control. The selected segment is painted from the
 * `data-theme` attribute in CSS, so it is right before this component hydrates.
 */
export default function ThemeSwitch() {
  const [preference, setPreference] = createSignal<ThemePreference>("system");

  onSettled(() => {
    setPreference(currentPreference());
  });

  const choose = (value: ThemePreference): void => {
    applyPreference(value);
    setPreference(value);
  };

  return (
    <div class="theme-switch" role="radiogroup" aria-label="Theme">
      <For each={options}>
        {option => (
          <label class="theme-option" data-value={option.value} title={option.label}>
            <input
              type="radio"
              name="theme"
              value={option.value}
              checked={preference() === option.value}
              onChange={() => choose(option.value)}
            />
            <svg
              xmlns="http://www.w3.org/2000/svg"
              viewBox={materialViewBox}
              width="20"
              height="20"
              fill="currentColor"
              aria-hidden="true"
            >
              <path d={materialIcons[option.icon]} />
            </svg>
            <span class="theme-label">{option.label}</span>
          </label>
        )}
      </For>
    </div>
  );
}
