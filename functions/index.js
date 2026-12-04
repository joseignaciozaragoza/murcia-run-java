const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const nodemailer = require("nodemailer");

initializeApp();

const SMTP_USER = defineSecret("SMTP_USER");
const SMTP_PASS = defineSecret("SMTP_PASS");

exports.sendProposalEmail = onDocumentCreated(
  {
    document: "mail/{mailId}",
    region: "europe-west1",
    secrets: [SMTP_USER, SMTP_PASS],
    retry: true
  },
  async (event) => {
    const data = event.data && event.data.data();
    if (!data || !data.message) {
      console.warn("Documento de correo sin contenido:", event.params.mailId);
      return;
    }

    // Destinatario fijo: las propuestas de MurciaRun solo se envían a esta cuenta.
    const to = "printcostpro2@gmail.com";
    const message = data.message;
    if (!message.subject || !message.text) {
      throw new Error("La propuesta no contiene asunto o texto.");
    }

    const user = SMTP_USER.value();
    const pass = SMTP_PASS.value();
    if (!user || !pass) {
      throw new Error("Faltan los secretos SMTP_USER o SMTP_PASS.");
    }

    const transporter = nodemailer.createTransport({
      host: "smtp.gmail.com",
      port: 465,
      secure: true,
      auth: { user, pass }
    });

    await transporter.sendMail({
      from: { name: "MurciaRun", address: user },
      to,
      replyTo: message.replyTo || undefined,
      subject: String(message.subject).slice(0, 180),
      text: String(message.text).slice(0, 10000)
    });
  }
);
