# Restaurant Ordering & Kitchen Management System

Java 21 + Maven + JUnit 5 ile geliştirilen konsol tabanlı restoran sipariş ve mutfak yönetim sistemi.

## İlk Kurulum (her ekip üyesi bir kez yapar)

1. **JDK 21** kur (Eclipse Temurin 21 veya Oracle JDK 21). Kontrol: `java --version`
2. **Git** kur ve GitHub hesabınla bağla. Collaborator davetini e-postandan kabul et.
3. Depoyu klonla ve `dev` dalına geç:

        git clone https://github.com/Nedreksa/restaurant-ordering-kitchen-system.git
        cd restaurant-ordering-kitchen-system
        git checkout dev

4. Derle ve testleri çalıştır (Maven kurmana gerek yok, wrapper dahil):
    - Windows: `.\mvnw.cmd clean test`
    - macOS/Linux: `./mvnw clean test`

   Sonunda `BUILD SUCCESS` görmelisin.

## Çalıştırma

Windows:

    .\mvnw.cmd clean package
    java -cp target/classes com.restaurant.app.Main

macOS/Linux:

    ./mvnw clean package
    java -cp target/classes com.restaurant.app.Main

## Dal Kuralları

- `main` ve `dev` dallarına **doğrudan push yapılmaz**; her şey Pull Request ile gider.
- Herkes kendi özellik dalında çalışır:
    - Üye 1: `feature/uye1-ordering` (paket: `com.restaurant.ordering`)
    - Üye 2: `feature/uye2-kitchen` (paket: `com.restaurant.kitchen`)
    - Üye 3: `feature/uye3-simulation` (paket: `com.restaurant.simulation`)
- Herkes yalnızca kendi paketindeki dosyalara dokunur.
- `com.restaurant.common` ortak sözleşmedir; ekip onayı olmadan değiştirilmez.
- Özellik dalını `dev` üzerinden aç:

        git checkout dev
        git pull origin dev
        git checkout -b feature/uyeX-modul

## Her Oturumda

1. `git pull origin dev` ile güncel hali al ve kendi dalına aktar.
2. Küçük, bağımsız parçalar halinde geliştir.
3. Commit öncesi `mvnw clean test` yeşil olmalı.
4. Commit mesajı: `feat(modül): ...`, `test(modül): ...`, `fix(modül): ...`, `refactor(modül): ...`, `chore(common): ...`
5. Dalını push et ve `dev` hedefli Pull Request aç.