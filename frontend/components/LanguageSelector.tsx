"use client";

interface LanguageSelectorProps {
  selectedLanguages: string[];
  onLanguageToggle: (lang: string) => void;
}

const languages = [
  { code: "ja", name: "日本語" },
  { code: "en", name: "英語" },
  { code: "fr", name: "フランス語" },
  { code: "es", name: "スペイン語" },
  { code: "de", name: "ドイツ語" },
  { code: "zh", name: "中国語" },
  { code: "ko", name: "韓国語" },
];

export default function LanguageSelector({
  selectedLanguages,
  onLanguageToggle,
}: LanguageSelectorProps) {
  return (
    <div className="language-selector">
      <h3 className="selector-title">翻訳する言語を選択</h3>
      <div className="language-list">
        {languages.map((lang) => (
          <label key={lang.code} className="language-item">
            <input
              type="checkbox"
              checked={selectedLanguages.includes(lang.code)}
              onChange={() => onLanguageToggle(lang.code)}
              className="language-checkbox"
            />
            <span className="language-name">{lang.name}</span>
          </label>
        ))}
      </div>
    </div>
  );
}

