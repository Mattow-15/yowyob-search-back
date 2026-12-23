# Architecture & maintenance — yowyob-search

Doc pour **les personnes qui maintiennent yowyob-search** (pas pour les intégrateurs — eux, voir
[`DEVELOPERS.md`](DEVELOPERS.md)). Objectif : comprendre comment le service est construit, **ce qui
a changé récemment (auth)**, comment le déployer et comment l'étendre.

---

## 1. Vue d'ensemble

yowyob-search est un **microservice de recherche autonome, multi-tenant**, accessible en HTTP par
n'importe quel projet. Il possède son **propre Elasticsearch dédié** et ne partage aucune base avec
le kernel.

```
  Projet intégrateur (backend)                       yowyob-search
  ────────────────────────────                       ─────────────
   create/update/delete  ──PUT/DELETE /api/index──►  IndexController ─► IndexingService ─► ES
   barre de recherche    ──GET /api/search───────►   SearchController ─► SearchService ─► ES dédié

   Auth de CHAQUE appel /api/** :
   X-Client-Id + X-Api-Key  ──(validés en live)──►   ClientAuthWebFilter ──GET /me──►  KERNEL
```

- **Stack** : Spring Boot 3.5.16 **WebFlux** + Spring Data **Elasticsearch réactif**, Java 21, fat jar Maven.
- **ES dédié** : sidecar `search-elasticsearch` (8.15.3), volume `search-es-data`, réseau privé
  `yowyob-search-net`. Le service est aussi sur le réseau partagé `yowyob` (Traefik + accès aux
  autres conteneurs, **dont le kernel**).
- **Exposition** : Traefik `https://search.yowyob.com` (Let's Encrypt).
- **OpenAPI/Swagger** : springdoc (`OpenApiConfig`). UI sur `/swagger-ui.html`, spec sur
  `/v3/api-docs` — **hors `/api/**`**, donc ouverts (le filtre d'auth n'intercepte que `/api/**`).
  Le bouton *Authorize* propose les 3 en-têtes (`X-Client-Id`/`X-Api-Key`/`X-Tenant-Id`).

---

## 2. ⚠️ Changement majeur (2026-06-26) — l'auth est maintenant **déléguée au kernel**

### Ce qui a changé et pourquoi
**Avant** : yowyob-search tenait sa propre liste de clés statiques (`SEARCH_API_KEYS` dans le `.env`).
Ajouter un client = éditer le `.env` + **redémarrer** le service. Lourd et désynchronisé du kernel.

**Exigence** (demande explicite) : *« l'ajout d'un clientApplication dans le kernel doit le faire
automatiquement dans yowyob-search et plus question de recharger yowyob-search ».*

**Après** : yowyob-search **ne gère plus aucune clé**. Pour chaque appel `/api/**`, il prend les
en-têtes `X-Client-Id` + `X-Api-Key` et les **valide en direct auprès du kernel** via
`GET /api/client-applications/me` (200 = valide). Résultat retenu dans un **cache mémoire** quelques
minutes pour ne pas marteler le kernel.

→ **Un clientApplication créé dans le kernel fonctionne immédiatement ici. Zéro config, zéro reload.**
C'est cohérent avec tout le reste de la plateforme : le **kernel est la source unique des identités**.

### Conséquences à connaître (maintenance)
- **Dépendance runtime au kernel** : si le kernel est injoignable, les couples non encore en cache
  sont rejetés (401). Les couples déjà validés restent acceptés jusqu'à expiration du cache.
- yowyob-search doit pouvoir **joindre le kernel** sur le réseau Docker `yowyob`
  (`KERNEL_BASE_URL`, défaut `http://kernel-core-kernel-layer-1:8080`).
- **Aucun secret** propre à yowyob-search à provisionner/roter. `SEARCH_API_KEYS` n'existe plus.

### Fichiers concernés
| Fichier | Rôle |
|---|---|
| `ClientAuthWebFilter` | Filtre HTTP : extrait `X-Client-Id`/`X-Api-Key`, 401 si refusé. `/actuator/**` laissé ouvert. |
| `ClientAuthenticationService` | Cache des couples validés. |
| `KernelClientRegistry` | Appelle `/me` du kernel. |
| `KernelAuthProperties` | `@ConfigurationProperties(prefix="yowyob.search.auth")` : `enabled`, `kernelBaseUrl`, `cacheTtlSeconds`. |
| `resources/application.yml` | bloc `yowyob.search.auth.*` (variables `SEARCH_AUTH_ENABLED`, `KERNEL_BASE_URL`, `SEARCH_AUTH_CACHE_TTL`). |
| ~~`config/SearchProperties.java`~~, ~~`config/ApiKeyWebFilter.java`~~ | **supprimés** (ancienne auth statique). |

### Comportement du cache
Clé de cache = `clientId + " " + apiKey` → instant d'expiration. Implémentation simple
(`ConcurrentHashMap`, pas d'éviction active : les entrées expirées sont juste ignorées et
ré-écrasées). Volume attendu faible (poignée de clients). Si un jour beaucoup de clés distinctes :
remplacer par un cache borné (Caffeine) — point d'extension identifié.

---

## 3. Le kernel POUSSE ses données ici (consolidation)

Depuis la même date, le kernel **n'a plus de recherche globale interne** : il pousse toutes ses
entités métier vers yowyob-search. C'est **un intégrateur comme un autre**, qui se trouve être le kernel.

- Côté kernel : un `GlobalSearchIndexConsumer` écoute tous les événements métier et appelle
  `PUT /api/index/{collection}/{id}` (ou `DELETE` sur `*_DELETED`), best-effort.
- Auth du kernel vers nous : il utilise le clientApplication **`yowyob-search`** (son `X-Client-Id`
  + son secret) — que notre filtre valide via `/me`, exactement comme tout le monde.
- `collection` = type d'agrégat en minuscules (`product`, `organization`, `user_account`…).

> À retenir : **aucun couplage de code** avec le kernel ici. On ne connaît que son URL (pour valider
> les identifiants). Le kernel nous parle uniquement via l'API HTTP publique `/api/index`.

---

## 4. Architecture hexagonale (ports et adaptateurs)

Un seul programme, un seul module Maven. Les dépendances vont **toujours de l'extérieur vers
l'intérieur** ; `HexagonalArchitectureTest` fait échouer le build sinon.

```
 adapter/in (web, security, scheduler, kafka)
      │ appelle
      ▼
 application/port/in ◄── application/service ──► application/port/out
                              │ utilise                 ▲ implémenté par
                              ▼                         │
                           domain            adapter/out (elasticsearch, embedding,
                                                          llm, geo, places, kernel)
```

| Dossier | Contenu | Dépend de |
|---|---|---|
| `domain/` | Modèle (`SearchDocument`, `SearchCriteria`…) et règles pures (`KeywordParser`, `DocumentFactory`…) | Java seul |
| `application/port/in` | Ce que l'application sait faire (`SearchDocuments`, `IndexDocuments`…) | domaine, Reactor |
| `application/port/out` | Ce dont elle a besoin (`DocumentSearch`, `EmbeddingGenerator`, `LanguageModel`…) | domaine, Reactor |
| `application/service` | Cas d'usage | ports, domaine |
| `infrastructure/adapter/in` | Contrôleurs HTTP, filtre d'auth, tâches planifiées, consumer Kafka | ports entrants |
| `infrastructure/adapter/out` | Elasticsearch, embeddings, IA, géocodage, lieux, Kernel | ports sortants |
| `infrastructure/config` | `ApplicationConfig` : assemble le tout | tout |

**Étendre**
- *Autre source d'embeddings* : nouvelle classe `EmbeddingGenerator`, choisie dans `EmbeddingConfig`
  (aujourd'hui : modèle ONNX intégré par défaut, service Python en option).
- *Autre fournisseur d'IA* : nouvelle classe `LlmProvider`, avec `@Order` pour sa priorité.
- *Autre source de lieux* : nouvelle classe `PlaceSource`.
- *Autre moteur ou autres index* : nouvelle implémentation de `DocumentSearch`.

**Isolation tenant** : garantie dans `SearchService` (le filtre `tenantId` vient de l'en-tête
`X-Tenant-Id` et est toujours appliqué). Ne jamais retirer ce filtre.

---

## 5. Configuration (variables d'environnement)

| Variable | Défaut | Rôle |
|---|---|---|
| `SERVER_PORT` | `8080` | port HTTP |
| `ELASTICSEARCH_URIS` | `http://localhost:9200` | ES dédié (en prod `http://search-elasticsearch:9200`) |
| `SEARCH_AUTH_ENABLED` | `true` | mettre `false` **en DEV seulement** pour désactiver l'auth |
| `KERNEL_BASE_URL` | `http://kernel-core-kernel-layer-1:8080` | URL interne du kernel pour valider `/me` |
| `SEARCH_AUTH_CACHE_TTL` | `300` | durée (s) de cache d'un couple validé |

`.env.example` documente le set de prod. **Plus de `SEARCH_API_KEYS`.**

---

## 6. Build, CI/CD, déploiement

- **CI/CD** : retirée pour l'instant (anciens workflows GitHub Actions supprimés) ; elle sera
  refaite. En attendant, pas de build ni de déploiement automatique sur push.
- **Déploiement** : manuel, avec `deploy/docker-compose.core.yml` + `.env` (Elasticsearch partagé
  du core) ; voir `deploy/README.md`.

> ⚠️ Les commits de ce dépôt n'ont **aucune attribution d'outil** (auteur `savhel`), c'est la règle.

---

## 7. Vérifier / déboguer en prod

```bash
# santé
curl -s https://search.yowyob.com/actuator/health        # → {"status":"UP"}

# auth : sans creds → 401 ; mauvaise clé → 401 ; vrai clientApplication kernel → 200
curl -s -o /dev/null -w '%{http_code}\n' "https://search.yowyob.com/api/search?q=x" \
  -H "X-Tenant-Id: 00000000-0000-0000-0000-000000000000"                                  # 401
curl -s "https://search.yowyob.com/api/search?q=x" \
  -H "X-Client-Id: <client>" -H "X-Api-Key: <secret>" -H "X-Tenant-Id: <tenant>"          # 200

# combien de docs au total (depuis le serveur, sur l'ES dédié) :
docker exec yowyob-search-search-elasticsearch-1 \
  curl -s "http://localhost:9200/yowyob-search-v2/_count"

# si 401 inattendu : vérifier que le conteneur joint le kernel
docker exec yowyob-search-yowyob-search-1 \
  wget -qO- http://kernel-core-kernel-layer-1:8080/api/client-applications/me \
  --header="X-Client-Id: <client>" --header="X-Api-Key: <secret>"
```

**Symptômes fréquents**
- *Tout en 401* → kernel injoignable depuis le conteneur (réseau `yowyob` ? `KERNEL_BASE_URL` ?) ou
  clientApplication révoqué côté kernel.
- *Un doc absent de la recherche mais présent dans `_count`* → tokenisation : voir §8.

---

## 8. Limites connues & pistes d'extension

- **Tokenisation / pertinence** : `title`/`content` utilisent un analyzer **edge-ngram** (préfixes
  2→20, `resources/elasticsearch/settings.json`) à l'indexation et `standard` à la recherche → la
  saisie partielle matche (`gmail` dans `x@gmail.com`, `arab` dans `Arabica`), façon « search as you
  type ». **Limite restante** : c'est du **préfixe**, pas de la sous-chaîne au milieu d'un mot
  (`mail` ne retrouve pas `gmail`). Pour du vrai infixe : passer le filtre `edge_ngram` en `ngram`
  (coût d'index supérieur) — bumper alors l'index en `-v3` + `_reindex` (cf. ci-dessous). Le
  `min_gram=2` implique que les requêtes d'1 seul caractère ne matchent pas par ngram.
- **Migration d'index (analyzer)** : l'analyzer d'un champ ne peut pas changer sur un index existant.
  Procédure : bumper `indexName` dans `SearchDoc` (`-vN`), déployer (Spring crée le nouvel index avec
  les settings), puis migrer les données : `POST /_reindex {"source":{"index":"...vN-1"},"dest":{"index":"...vN"}}`
  sur l'ES dédié (le `_source` est copié et **ré-analysé** avec le nouveau mapping). Supprimer
  l'ancien index ensuite.
- **Cache d'auth** : `ConcurrentHashMap` simple (cf. §2). Passer à Caffeine si beaucoup de clés.
- **Ingestion** : push HTTP uniquement. Un connecteur Kafka d'auto-ingestion reste envisageable.
- **Réindexation full** : pas de job de backfill intégré ; les intégrateurs rejouent via `_bulk`.
- **Entitlements** : on n'applique que l'isolation tenant. On ne filtre pas par service/rôle du
  clientApplication (le `/me` du kernel renvoie pourtant ses `allowedServiceCodes` — exploitable si
  on veut restreindre les `collection` visibles par client).
