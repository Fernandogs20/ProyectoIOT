const functions = require("firebase-functions");
const admin = require("firebase-admin");

admin.initializeApp();

exports.enviarNotificacion = functions.https.onCall(async (data, context) => {
  const {token, titulo, mensaje, tipo} = data;

  if (!token) {
    throw new functions.https.HttpsError("invalid-argument", "Token requerido");
  }

  const payload = {
    notification: {
      title: titulo,
      body: mensaje,
    },
    data: {
      tipo: tipo || "nuevo_mensaje",
      mensaje: mensaje,
    },
    token: token,
  };

  try {
    const response = await admin.messaging().send(payload);
    console.log("✅ Notificación enviada:", response);
    return {success: true, messageId: response};
  } catch (error) {
    console.error("❌ Error enviando notificación:", error);
    throw new functions.https.HttpsError("internal", error.message);
  }
});
