package pl.elasticname.core.model

import java.sql.Timestamp
import org.slf4j.LoggerFactory
import pl.elasticname.protocol.User
import play.api.libs.mailer.{Email, MailerClient}
import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

case class Invoice(
  id: Int,
  number: String,
  date: Timestamp,
  amountNett: Double,
  amountVat: Double,
  amountGross: Double,
  userId: Int,
  userName: String
)

object Invoices {

  private val log = LoggerFactory.getLogger("invoices")

  def formatInvoiceNumber(id: Int, date: Timestamp): String = {
    val cal = java.util.Calendar.getInstance()
    cal.setTime(date)
    val year = cal.get(java.util.Calendar.YEAR)
    val month = cal.get(java.util.Calendar.MONTH) + 1
    f"FV/$year%04d/$month%02d/$id%04d"
  }

  def sendInvoiceEmail(user: User, payment: Payment, mailer: MailerClient): Boolean = {
    try {
      val invNumber = formatInvoiceNumber(payment.id, payment.date)
      val nett = payment.amount / 1.23
      val vat = payment.amount - nett
      val gross = payment.amount

      val emailBody =
        s"""
           |<!DOCTYPE html>
           |<html>
           |<head><meta charset="utf-8"></head>
           |<body style="font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; background-color: #0b0f19; padding: 24px; color: #f1f5f9; margin: 0;">
           |  <div style="max-width: 600px; margin: 0 auto; background: #0f172a; border-radius: 12px; overflow: hidden; box-shadow: 0 10px 30px rgba(0,0,0,0.5); border: 1px solid rgba(0, 242, 254, 0.25);">
           |    <div style="background: linear-gradient(135deg, #0f172a 0%, #1e293b 100%); padding: 28px 24px; text-align: center; border-bottom: 1px solid rgba(0, 242, 254, 0.3);">
           |      <h1 style="margin: 0; font-size: 26px; color: #00f2fe; letter-spacing: -0.02em;">⚡ Adcelero.pl</h1>
           |      <p style="margin: 6px 0 0; font-size: 14px; color: #94a3b8;">Oficjalny Rejestrator Domen NASK • Faktura VAT</p>
           |    </div>
           |    <div style="padding: 28px 24px;">
           |      <p style="font-size: 15px; margin-top: 0;">Dzień dobry,</p>
           |      <p style="font-size: 14px; color: #cbd5e1; line-height: 1.6;">
           |        Dziękujemy za realizację płatności w serwisie <strong>Adcelero.pl</strong>. Poniżej znajdują się szczegóły wystawionego dokumentu księgowego:
           |      </p>
           |      
           |      <table style="width: 100%; border-collapse: collapse; margin: 24px 0; font-size: 14px; background: rgba(255,255,255,0.02); border-radius: 8px; overflow: hidden; border: 1px solid rgba(255,255,255,0.08);">
           |        <tr style="border-bottom: 1px solid rgba(255,255,255,0.06); background: rgba(0, 242, 254, 0.05);">
           |          <td style="padding: 12px 16px; color: #94a3b8; width: 40%;">Numer Faktury:</td>
           |          <td style="padding: 12px 16px; font-family: monospace; font-weight: bold; color: #38bdf8; font-size: 15px;">$invNumber</td>
           |        </tr>
           |        <tr style="border-bottom: 1px solid rgba(255,255,255,0.06);">
           |          <td style="padding: 12px 16px; color: #94a3b8;">Data wystawienia:</td>
           |          <td style="padding: 12px 16px; font-weight: 500; color: #f1f5f9;">${payment.date.formatted("%td.%1$tm.%1$tY")}</td>
           |        </tr>
           |        <tr style="border-bottom: 1px solid rgba(255,255,255,0.06);">
           |          <td style="padding: 12px 16px; color: #94a3b8;">Kwota netto:</td>
           |          <td style="padding: 12px 16px; color: #f1f5f9;">${"%.2f".format(nett).replace('.', ',')} zł</td>
           |        </tr>
           |        <tr style="border-bottom: 1px solid rgba(255,255,255,0.06);">
           |          <td style="padding: 12px 16px; color: #94a3b8;">Podatek VAT 23%:</td>
           |          <td style="padding: 12px 16px; color: #f1f5f9;">${"%.2f".format(vat).replace('.', ',')} zł</td>
           |        </tr>
           |        <tr style="background: rgba(16, 185, 129, 0.1);">
           |          <td style="padding: 14px 16px; font-weight: bold; color: #34d399;">Kwota brutto (opłacono):</td>
           |          <td style="padding: 14px 16px; font-weight: bold; color: #34d399; font-size: 16px;">${"%.2f".format(gross).replace('.', ',')} zł</td>
           |        </tr>
           |      </table>
           |      
           |      <p style="font-size: 13px; color: #94a3b8; line-height: 1.5;">
           |        Faktura jest również dostępna do pobrania w formacie PDF w Twoim panelu klienta w zakładce <a href="https://adcelero.pl/account/invoices" style="color: #38bdf8; text-decoration: underline;">Faktury VAT</a>.
           |      </p>
           |      
           |      <div style="text-align: center; margin: 28px 0 10px;">
           |        <a href="https://adcelero.pl/account/invoices" style="background: linear-gradient(135deg, #00f2fe 0%, #4facfe 100%); color: #0b0f19; padding: 12px 28px; border-radius: 8px; text-decoration: none; font-weight: bold; font-size: 14px; display: inline-block;">
           |          Przejdź do Panelu Klienta →
           |        </a>
           |      </div>
           |    </div>
           |    <div style="background: rgba(0,0,0,0.3); padding: 16px; text-align: center; font-size: 12px; color: #64748b; border-top: 1px solid rgba(255,255,255,0.06);">
           |      Adcelero Sp. z o.o. | Rejestrator Domen NASK | ul. Prosta 20, 00-850 Warszawa | NIP: 5252819401
           |    </div>
           |  </div>
           |</body>
           |</html>
        """.stripMargin

      mailer.send(
        Email(
          subject = s"Faktura VAT $invNumber – Potwierdzenie operacji Adcelero.pl",
          from = "info@adcelero.pl",
          to = Seq(user.user),
          bodyHtml = Some(emailBody)
        )
      )
      log.info(s"Sent invoice email for $invNumber to ${user.user}")
      true
    } catch {
      case e: Exception =>
        log.warn(s"Could not send invoice email to ${user.user}: ${e.getMessage}")
        false
    }
  }
}
