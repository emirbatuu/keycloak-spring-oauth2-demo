# Keycloak Entegrasyonu - Staj Projesi

## Proje hakkında

Bu proje kapsamında Keycloak'ı araştırıp, üzerine basit bir entegre yazılım geliştirmem istendi. Ben de Keycloak'ı sıfırdan kurup, onunla konuşan basit bir Java API yazdım. Aşağıda ne yaptığımı, nasıl yaptığımı ve yolda neyle karşılaştığımı anlattım.

Not: Görev "entegre yazılımlar" olarak biraz açık uçlu verildiği için ben de kendi inisiyatifimle en temel ve gösterilebilir senaryoyu seçtim: gerçek bir kullanıcı girişi + rol bazlı yetkilendirme yapan bir API.

Not 2: 2. sınıf bilgisayar mühendisliği öğrencisiyim, Keycloak'a bu projeden önce hiç dokunmamıştım. Kavramları öğrenirken ve debug sürecinde Claude'dan (AI asistan) yardım aldım, ama her adımı kendim uyguladım ve neden öyle yaptığımı anlayarak ilerledim - aşağıdaki "karşılaştığım sorunlar" kısmı da bunun kanıtı, hepsini kendim yaşayıp çözdüm.

**Güncelleme (2. gün):** İlk günkü demoyu genişlettim - artık Docker Compose ile tek komutla ayağa kalkıyor (ve veriler kalıcı, her seferinde realm/client/user'ı yeniden kurmak zorunda değilim), ayrıca JWT içindeki kullanıcı bilgilerini okuyan bir `/profile` endpoint'i ekledim.

## Kullandığım teknolojiler

- **Keycloak** (Docker üzerinden, `quay.io/keycloak/keycloak:latest` image'ı)
- **Java + Spring Boot** (Maven, Spring Web + OAuth2 Resource Server)
- **IntelliJ IDEA**
- Test için terminal/curl

Başta C# ile gitmeyi düşünmüştüm çünkü stajın diğer projesinde (EduDesk) C# kullanıyordum, ama Keycloak zaten Java tabanlı bir proje olduğu için ve ben Java'yı daha rahat bildiğim için Spring Boot'a geçtim. Bence doğru karardı, öğrenme hızım arttı.

## Ne yaptım (adım adım)

### 1. Keycloak kurulumu

İlk günü Keycloak'ı `docker run` ile ayağa kaldırarak geçirdim, ama her `docker run` yeni bir container yarattığı için container'ı her yeniden başlattığımda realm/client/user hepsi siliniyordu - bu epey zamanımı aldı, sürekli aynı şeyleri tekrar kurmak zorunda kaldım.

2. günde bunu **Docker Compose** ile çözdüm. Artık proje kökünde bir `docker-compose.yml` var:

```yaml
services:
  keycloak:
    image: quay.io/keycloak/keycloak:latest
    container_name: authtake-keycloak
    ports:
      - "8080:8080"
    environment:
      KC_BOOTSTRAP_ADMIN_USERNAME: admin
      KC_BOOTSTRAP_ADMIN_PASSWORD: admin
    volumes:
      - keycloak_data:/opt/keycloak/data
    command: start-dev

volumes:
  keycloak_data:
    external: true
    name: keycloak_data
```

Artık sadece `docker compose up -d` diyorum, veriler kalıcı bir Docker volume'da (`keycloak_data`) tutulduğu için container'ı durdurup tekrar başlatsam bile realm/client/user hepsi duruyor. Durdurmak için de `docker compose down` yeterli.

Admin panelinden (`http://localhost:8080/admin`) içeri girip bir realm oluşturdum: **authtake**

Realm içinde:
- Bir **client** oluşturdum: `authtake-demo-app` (OpenID Connect, confidential client)
- Bir **test kullanıcısı** oluşturdum: `emir`
- Kullanıcıya bir şifre atadım ve bir **realm role** oluşturup (`admin`) kullanıcıya bağladım

### 2. Token alma (Direct Access Grant)

Normalde production'da tarayıcı üzerinden Authorization Code Flow kullanılır ama ben öğrenme/test amaçlı olduğu için Keycloak client'ta "Direct access grants" seçeneğini açıp, terminalden username+password ile direkt token alacak şekilde test ettim:

```
curl -X POST http://localhost:8080/realms/authtake/protocol/openid-connect/token \
  -d "grant_type=password" \
  -d "client_id=authtake-demo-app" \
  -d "client_secret=<secret>" \
  -d "username=emir" \
  -d "password=<sifre>"
```

Dönen JWT'yi jwt.io mantığıyla decode edip içeriğine baktım (`realm_access.roles`, `iss`, `aud`, `exp` gibi alanlar). Token'ın 5 dakikalık kısa bir ömrü var, bu da normal - güvenlik açısından mantıklı çünkü çalınırsa hasarı sınırlı oluyor.

### 3. Spring Boot API

Spring Initializr üzerinden bir proje oluşturdum (Spring Web + OAuth2 Resource Server bağımlılıklarıyla). `application.properties` dosyasına Keycloak'ın issuer adresini yazdım:

```
spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8080/realms/authtake
server.port=8081
```

Bu satır sayesinde Spring, gelen her isteğin `Authorization: Bearer <token>` header'ındaki JWT'yi otomatik olarak Keycloak'a sorup doğruluyor. Ben hiçbir doğrulama kodu yazmadım, sadece bu config yeterli oldu.

Üç endpoint yazdım:
- `/hello` - login olmuş herhangi bir kullanıcı girebiliyor
- `/admin` - sadece `admin` rolüne sahip kullanıcı girebiliyor
- `/profile` - JWT'nin içindeki claim'leri (username, email, name) okuyup JSON olarak dönüyor, yani token içindeki bilgiyi gerçek bir işte kullanma örneği

### 4. Rol bazlı yetkilendirme (RBAC)

Bu kısımda küçük bir teknik detayla uğraştım: Keycloak, rolleri JWT içinde `realm_access.roles` altında tutuyor ama Spring Security varsayılan olarak rolleri farklı bir formatta bekliyor. Bu yüzden bir `KeycloakRoleConverter` sınıfı yazmam gerekti - bu sınıf JWT'deki rolleri alıp Spring'in anlayacağı `ROLE_xxx` formatına çeviriyor. Sonra bunu `SecurityConfig` içinde `/admin` endpoint'ine `hasRole("admin")` şartıyla bağladım.

## Test sonuçları

Üç senaryoyu test ettim, üçü de bekelendiği gibi çalıştı:

| Senaryo | Beklenen | Sonuç |
|---|---|---|
| Token olmadan `/admin`'e istek | 401 Unauthorized | ✅ |
| `admin` rolü olmayan/authenticated kullanıcı `/hello`'ya istek | 200 OK | ✅ |
| `admin` rolü olan kullanıcı `/admin`'e istek | 200 OK | ✅ |
| Authenticated kullanıcı `/profile`'a istek (JWT claim'leri okuyor) | 200 OK, JSON kullanıcı bilgisi | ✅ |

## Karşılaştığım sorunlar (ve nasıl çözdüm)

Yolda birkaç sorunla uğraştım, not düşmek istedim çünkü bence bunlar da öğrenme sürecinin parçası:

- **Realm adında görünmeyen boşluk sorunu:** Realm adını yazarken fark etmeden sona bir boşluk ekliyordum (`authtake ` gibi), bu da URL'lerin `%20` içermesine ve "page not found" hatasına sebep oluyordu. Realm'i tamamen silip, terminalden panoya kopyaladığım temiz bir string ile tekrar oluşturarak çözdüm. `curl -I` ile adım adım test ederek nerede sorun olduğunu (tarayıcı cache'i mi, gerçek bir 404 mü) ayırt ettim.
- **Docker container her yeniden başlatmada verinin silinmesi:** `docker run` ile her seferinde sıfırdan bir container oluşuyor, yani realm/client/user hepsi kayboluyor. Bir sonraki adımda (vaktim olursa) buna bir volume ekleyip kalıcı hale getirmeyi düşünüyorum.
- **Converter tip uyuşmazlığı:** İlk yazdığım `KeycloakRoleConverter`, Spring'in beklediği interface'i değil yanlış bir interface'i implement ediyordu (`Converter<Jwt, AbstractAuthenticationToken>` yerine `Converter<Jwt, Collection<GrantedAuthority>>` olması gerekiyormuş). Derleme hatasından anlayıp düzelttim.
- **"Account is not fully set up" hatası:** Token almaya çalışırken bu hatayı aldım, sebebini bulmak epey vaktimi aldı. Sonunda anladım ki kullanıcıyı oluştururken email/isim gibi alanları boş bırakmışım, bunları doldurunca (email, first name, last name) sorun çözüldü.
- **Docker Compose'a geçerken volume karışıklığı:** İlk `docker-compose.yml`'da volume'u sade şekilde tanımlayınca, Compose kendi otomatik isimlendirmesiyle (`demo-api_keycloak_data`) yepyeni bir volume oluşturdu, benim elle oluşturduğum `keycloak_data` volume'unu görmedi - bu da yine verilerin sıfırlanmasına sebep oldu. `external: true` ile "bu volume'u sen yaratma, var olanı kullan" demem gerekti.
- **Dosya yanlış klasöre kaydedilmesi:** `docker-compose.yml`'ı IntelliJ'de oluştururken önce yanlışlıkla `src` klasörünün içine kaydetmişim, proje kökü yerine - `docker compose up` komutu dosyayı bulamayınca fark ettim.

## Öğrendiklerim / notlar

- OAuth2/OIDC teorik olarak bildiğim bir konuydu ama gerçekten elle kurunca çok daha oturdu, özellikle token'ın içeriğini kendi gözümle görmek (hangi claim ne işe yarıyor) faydalı oldu.
- Keycloak'ın kendisi de Java/Quarkus tabanlı olduğu için Spring Security ile entegrasyonu oldukça olgun ve dokümantasyonu iyi.
- Debug sürecinde curl ile adım adım test etmenin (tarayıcıya güvenmeden) ne kadar değerli olduğunu deneyimledim - tarayıcı cache'i bazen yanıltıcı olabiliyor.

## Sonraki adımlar (vaktim olursa)

- Basit bir frontend ekleyip uçtan uca (login ekranından API'ye kadar) tam bir akış göstermek - şu ana kadar hep curl/terminal üzerinden test ettim, gerçek bir tarayıcı akışı (Authorization Code Flow) henüz yok
- İkinci bir client ekleyip SSO senaryosunu (aynı realm'e bağlı iki farklı uygulama, tek login) denemek
