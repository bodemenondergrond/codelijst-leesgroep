# codelijst-leesgroep

## Samenvatting

De codelijst 'leesgroep' bevat de systeem-leesgroepen van Databank Ondergrond Vlaanderen (DOV): groepen van organisaties die leestoegang hebben tot specifieke DOV-gegevens.
De lijst wordt gepubliceerd als SKOS concept scheme via Linked Data op https://data.bodemenondergrond.vlaanderen.be/id/conceptscheme/leesgroep.

## Projectinhoud

In dit project worden het bronbestand en de verschillende verspreidingsvormen van de codelijst beheerd.
Het project bevat ook de scripts om de lijst om te zetten naar webformaten.

| Pad | Inhoud |
| --- | --- |
| `src/source/codelijst-source.csv` | bronbestand van de codelijst |
| `src/source/config.yml` | configuratie: paden, prefixen en metadata (DCAT) |
| `src/source/context.json` | JSON-LD context: mapping van de csv-kolommen naar RDF |
| `src/main/resources/.../conceptscheme/leesgroep/` | gegenereerde verspreidingsvormen: ttl, nt, jsonld, json, csv, parquet en xsd |
| `src/main/resources/.../ontology/leesgroep-ap-constraints/` | applicatieprofiel (SHACL) waartegen de codelijst gevalideerd wordt |

## Vereisten

- Node.js (zie `node.version` in `pom.xml`)
- pnpm 11.6.0 (zie `packageManager` in `package.json`), bijvoorbeeld via `corepack enable`
- Maven, voor een volledige build

Installeer de libraries met:

```
pnpm install --frozen-lockfile
```

Gebruik geen `npm install`: de versies liggen vast in `pnpm-lock.yaml`.

## Wijzigingen aan de codelijst doorvoeren

1. Pas het bronbestand `src/source/codelijst-source.csv` aan. Zorg dat elke rij evenveel kolommen heeft als de hoofding.
2. Genereer de verspreidingsvormen:

   ```
   pnpm run create_skos
   ```

   Dit zet de csv om naar SKOS en schrijft ttl, nt, jsonld, json, csv, parquet en een xsd-enumeratie naar `src/main/resources`.
   De RDF wordt eerst gevalideerd tegen het applicatieprofiel. Als de validatie faalt, wordt er niets geschreven en staat het rapport in `validation/`.
3. Commit het bronbestand samen met de gegenereerde bestanden. Vermeld in de commitboodschap het Jira-ticket.

Jenkins genereert de bestanden bij elke build opnieuw uit `src/source` en laat de build falen als ze afwijken van wat gecommit is.
Commit dus nooit een gewijzigd bronbestand zonder de bestanden opnieuw te genereren.

Een kolom in de csv komt alleen in de output terecht als ze in `context.json` gemapt is en als het applicatieprofiel het bijhorende predicaat toelaat.

## Metadata

```
pnpm run create_metadata
```

Dit maakt de DCAT-metadata (catalogus en dataset, met alle releases uit Artifactory) en een ODCS-datacontract aan in `temp/`.
De teksten komen uit het blok `metadata` in `src/source/config.yml`. `temp/` staat in `.gitignore`: Maven verpakt de metadata bij de build.

## Versienummer

Het `version`-element in `pom.xml` bevat het SNAPSHOT-versienummer van de volgende release.
Voorbeeld: is `0.1.0` de huidige release, dan staat er `0.1.1-SNAPSHOT`.

## Build en release

Elke push start een build in Jenkins (`Jenkinsfile.groovy`). Maven installeert daarbij node en pnpm, genereert de SKOS-bestanden en de metadata, en controleert of de gegenereerde bestanden overeenkomen met wat gecommit is.
Een build van `main` zet het resultaat bovendien in Artifactory.

Lokaal een volledige build draaien:

```
mvn clean install
```

Een release start je in Jenkins door een build van `main` te starten met de release-parameter.
Jenkins verhoogt dan het versienummer, maakt de tag, zet de release-jars in Artifactory en meldt de release in Rocket.Chat (`#dov-data`).

## Publicatie in Virtuoso

`src/99_deploy_latest.js` haalt de laatste release uit Artifactory en zet die in de named graph
`https://data.bodemenondergrond.vlaanderen.be/id/graph/codelijst-leesgroep`.
Een wijziging die nog niet gereleased is, wordt dus niet gepubliceerd.

1. Zet `omgeving` in `src/99_deploy_latest.js` op `on` (ontwikkel), `oe` (oefen) of `pr` (productie). Commit deze wijziging niet.
2. Voer uit:

   ```
   pnpm run deploy
   ```

De credentials worden door `src/utils/setenv.js` in `src/.env` gezet. Beide bestanden staan in `.gitignore`.
