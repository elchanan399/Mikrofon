# מיקרופון 1.4
קוד המקור של אפליקציית "מיקרופון" (E.Z.).

- `src/ez/mikrofon/core` – מנוע השמע, 65 הקולות והמסכים
- `src/ez/mikrofon` – החיבור לאנדרואיד
- `build.sh` – בנייה וחתימה (Ubuntu 24.04: `apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java android-framework-res default-jdk zip`)
- `key.jks` – מפתח החתימה, סיסמה `mikrofon`. בלעדיו אי אפשר להתקין עדכון מעל הגרסה הקיימת. לא לפרסם.
