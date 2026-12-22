# Déploiement du backend Yowyob Search — serveur du Kernel, Elasticsearch partagé du core

Ce dossier déploie le backend et le service d'embeddings **sans Elasticsearch dédié**.
Le frontend est déployé depuis le dépôt **yowyob-search-front**, après celui-ci.

| Service | Rôle | Exposé |
|---|---|---|
| `yowyob-embeddings` | texte → vecteur 384 dimensions | non (réseau privé) |
| `yowyob-search` | backend de recherche, connecté à l'ES du core | `/api/search`, `/api/index`, `/api/geo`, `/api/crawler`, `/actuator` |

Différences avec l'ancien compose de prod (retiré, il lançait un ES dédié) :

- plus de service `search-elasticsearch` : rien n'est téléchargé ni lancé pour ES ;
- l'URL et les identifiants de l'ES viennent du `.env` (plus rien en dur) ;
- l'IA est désactivée par défaut (`SEARCH_AI_ENABLED=false`) : aucune clé Groq n'est nécessaire ;
- limites mémoire sur chaque conteneur.

## Prérequis à obtenir

- **Core** : URL interne de l'ES (version 8.4 minimum), identifiants, réseau Docker.
- **Droits ES** du compte sur l'index `yowyob-search-v3` : `create_index`, `read`, `write`,
  `view_index_metadata`, `manage`, plus `monitor` au niveau cluster.
  Le nom d'index est fixé dans le code (`SearchDoc.java`) ; l'appli le crée au démarrage s'il
  n'existe pas. Si le core impose un autre nom, ou un index existant, le code devra être adapté.
- **Kernel** : tenant officiel ; client application (`clientId` + `apiKey`) pour la sync des organisations.
- **Serveur** : réseau Docker `yowyob`, Traefik (`websecure`, `letsencrypt`), DNS du domaine,
  Docker et accès Internet (les images sont construites sur le serveur).

## Mise en route

```bash
# sur le serveur
git clone https://github.com/Mattow-15/yowyob-search-back.git ~/yowyob-search-back
cd ~/yowyob-search-back/deploy
cp .env.core.example .env && nano .env

# 1. Vérifier l'accès à l'ES du core depuis le réseau Docker
docker run --rm --network yowyob curlimages/curl -s -u "$ES_USERNAME:$ES_PASSWORD" "$ELASTICSEARCH_URIS"

# 2. Valider la configuration (signale toute variable obligatoire manquante)
docker compose -f docker-compose.core.yml config >/dev/null && echo OK

# 3. Lancer
docker compose -f docker-compose.core.yml up -d --build
docker compose -f docker-compose.core.yml ps
```

Si l'ES du core est sur un autre réseau que `yowyob`, renseigner `ES_NETWORK` dans le `.env` et
ajouter `-f docker-compose.core.es-network.yml` à chaque commande.

## Vérifications

```bash
curl -s https://search.yowyob.com/actuator/health            # {"status":"UP"}
docker compose -f docker-compose.core.yml logs yowyob-search | grep -iE "elasticsearch|error"
```

L'index est vide au premier démarrage. Pour le remplir :

```bash
curl -X POST https://search.yowyob.com/api/crawler/run \
  -H "X-Client-Id: <clientId>" -H "X-Api-Key: <apiKey>"
```

Le crawler repasse ensuite automatiquement toutes les 6 heures.

## Retour arrière

Revenir au commit précédent (`git checkout <commit>`), puis
`docker compose -f docker-compose.core.yml up -d --build`.
