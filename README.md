# methodmesh-intellij

Plugin oficial do **MethodMesh** para **IntelliJ IDEA** (2024.2+), embutindo o canvas espacial diretamente na IDE via **JCEF**.

## Recursos

- **Tool Window "MethodMesh":** embute a interface web completa do MethodMesh direto no IntelliJ, iniciando automaticamente o backend local numa porta livre para o projeto aberto e encerrando-o ao fechar o projeto.
- **Clique direito → "Explore in MethodMesh" (`Ctrl+Alt+M`):** abre instantaneamente no canvas o método Java sob o cursor (também disponível no Project View).
- **Jump-to-Source nativo (`JBCefJSQuery`):** clicar no botão "Abrir na IDE" em qualquer nó ou no Type Inspector navega diretamente para o arquivo e linha exata dentro do próprio IntelliJ, sem depender de protocolos externos do sistema.
- **Auto-contido:** ao compilar com `buildPlugin`, embute automaticamente `../methodmesh-api/target/methodmesh-standalone.jar` dentro do `.zip` do plugin (também sobrescrevível em **Settings → Tools → MethodMesh** ou via `METHODMESH_JAR`).

## Build do Plugin (`.zip` instalável)

1. Garanta que o JAR standalone foi gerado:
   ```powershell
   ..\methodmesh-api\scripts\build-standalone.ps1
   ```
2. Gere o `.zip` do plugin (o script detecta automaticamente o JBR do IntelliJ em `localIdePath`):
   ```powershell
   .\build-plugin.ps1
   ```
   O pacote instalável é gerado em `build/distributions/methodmesh-intellij-2.1.0.zip` (já com o `methodmesh-standalone.jar` embutido em `backend/`).

3. Instale no IntelliJ IDEA:
   - **Settings → Plugins → ⚙️ → Install Plugin from Disk...**
   - Selecione `build/distributions/methodmesh-intellij-2.1.0.zip` e reinicie a IDE.

## Testar em Sandbox IDE

```powershell
.\gradlew.bat runIde
```

## Publicando uma Release no GitHub

O workflow [`.github/workflows/release.yml`](.github/workflows/release.yml) gera e publica automaticamente no **GitHub Releases** tanto o `methodmesh-intellij-<versão>.zip` quanto o `methodmesh-standalone.jar` sempre que uma tag `v*` é enviada (ou via **Actions → Release → Run workflow**):

```powershell
git tag v2.1.0
git push origin v2.1.0
```

*(Se os repositórios `methodmesh-api` / `methodmesh-fe` forem privados, adicione um Personal Access Token com permissão `contents:read` no secret `GH_REPOS_TOKEN` do repositório `methodmesh-intellij`.)*

*(O caminho da instalação local do IntelliJ pode ser ajustado em `gradle.properties` via `localIdePath`.)*
