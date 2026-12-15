// tailwind.config.js
module.exports = {
  content: ["./src/**/*.{js,jsx}"],
  darkMode: "class",
  theme: {
    extend: {
      colors: {
        paper: { DEFAULT: "#F4F6F9", dark: "#0E1320" },
        surface: { DEFAULT: "#FFFFFF", dark: "#172036" },
        // faint and the field border switch with the theme (CSS variables in index.css) to keep AA contrast.
        // soft-dark: secondary text on dark surfaces (slate-400).
        ink: { DEFAULT: "#182033", soft: "#4A5468", "soft-dark": "#94A3B8", faint: "rgb(var(--ink-faint) / <alpha-value>)" },
        line: { DEFAULT: "#DDE2EA", dark: "#27314A", field: "rgb(var(--line-field) / <alpha-value>)" },
        tag: { DEFAULT: "#F2C230", deep: "#D9A90F" },
        cobalt: { DEFAULT: "#2547D0", hover: "#1C38A8", light: "#7C95F2" },
        // Status colours. DEFAULT/strong are text on light surfaces, light/pale are text on dark ones,
        // soft is a light fill, vivid is for dots, icons and translucent fills.
        danger: { DEFAULT: "#B91C1C", strong: "#991B1B", soft: "#FEF2F2", vivid: "#EF4444", light: "#F87171", pale: "#FCA5A5" },
        success: { strong: "#065F46", soft: "#D1FAE5", vivid: "#10B981", pale: "#6EE7B7" },
        warning: { DEFAULT: "#B45309", vivid: "#F59E0B", light: "#FBBF24" },
      },
      fontFamily: {
        display: ['"Bricolage Grotesque"', "ui-sans-serif", "system-ui", "sans-serif"],
        sans: ["Figtree", "ui-sans-serif", "system-ui", "sans-serif"],
      },
      keyframes: {
        drawerIn: { "0%": { transform: "translateX(100%)" }, "100%": { transform: "translateX(0)" } },
        sheetIn: { "0%": { transform: "translateY(100%)" }, "100%": { transform: "translateY(0)" } },
        fadeIn: { "0%": { opacity: 0 }, "100%": { opacity: 1 } },
        toastIn: {
          "0%": { opacity: 0, transform: "translateY(-8px)" },
          "100%": { opacity: 1, transform: "translateY(0)" },
        },
        swing: {
          "0%": { transform: "rotate(-7deg)" },
          "60%": { transform: "rotate(3deg)" },
          "100%": { transform: "rotate(-2deg)" },
        },
      },
      animation: {
        "drawer-in": "drawerIn 0.28s cubic-bezier(0.2, 0.8, 0.2, 1)",
        "sheet-in": "sheetIn 0.28s cubic-bezier(0.2, 0.8, 0.2, 1)",
        "fade-in": "fadeIn 0.2s ease-out",
        "toast-in": "toastIn 0.22s ease-out",
        swing: "swing 1.1s cubic-bezier(0.3, 1.4, 0.5, 1) both",
      },
    },
  },
  plugins: [],
};
