# Changelog

## DeviceKit 1.1.0

Novidades (o código da 1.0.0 continua funcionando sem mudança):
- **`NetworkKit`**: `status`, `isOnline`, `observe` (Flow) e `watch` (respeita o ciclo de vida da tela). "Online" significa internet testada pelo Android; Wi-Fi sem internet conta como offline.
- **`BluetoothKit`**: busca de aparelhos Bluetooth LE com hardware, permissões por versão do Android e pedido para ligar o Bluetooth já tratados.
- **`PermissionKit`**:
  - conhece a versão do Android em que cada permissão apareceu (Bluetooth, Wi-Fi por perto, mídia, segundo plano). Num aparelho mais antigo, a permissão é pulada em vez de voltar como negada;
  - o diálogo do sistema mostra só as permissões que faltam.
- A lib declara `ACCESS_NETWORK_STATE`, uma permissão normal: não abre diálogo.

## DeviceKit 1.0.0 e UtilKit 1.0.0

Primeira versão.
