package org.exoplatform.leadcapture.services;

import static org.exoplatform.leadcapture.Utils.ALLOWED_MAIL_DOMAIN;
import static org.exoplatform.leadcapture.Utils.EMPTY_STR;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.utils.StringCommonUtils;
import org.exoplatform.leadcapture.Utils;
import org.exoplatform.leadcapture.dto.LeadCaptureSettings;
import org.exoplatform.leadcapture.entity.LeadEntity;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.mail.MailService;
import org.exoplatform.services.mail.Message;

public class LCMailService {

  /**
   * Placeholder of a mail template replaced by the URL of the resource the lead
   * asked for. Being a prefix of {@code $RESOURCE_NAME}, it also finds that
   * placeholder, which is left unresolved in the same case.
   */
  public static final String         RESOURCE_PLACEHOLDER = "$RESOURCE";

  private static final Log           LOG                  = ExoLogger.getLogger(LCMailService.class);

  private MailService                mailService;

  private LeadCaptureSettingsService leadCaptureSettingsService;

  public LCMailService(MailService mailService, LeadCaptureSettingsService leadCaptureSettingsService) {
    this.mailService = mailService;
    this.leadCaptureSettingsService = leadCaptureSettingsService;
  }

  public static String convertCodeHTML(String s) {
    if (StringUtils.isEmpty(s))
      return EMPTY_STR;
    s = s.replaceAll("(<p>((\\&nbsp;)*)(\\s*)?</p>)|(<p>((\\&nbsp;)*)?(\\s*)</p>)", "<br/>").trim();
    s = s.replaceFirst("(<br/>)*", EMPTY_STR);
    s = s.replaceAll("(\\w|\\$)(>?,?\\.?\\*?\\!?\\&?\\%?\\]?\\)?\\}?)(<br/><br/>)*", "$1$2");
    try {
      s = s.replaceAll("(https?|ftp)://", " $0")
           .replaceAll("(=\"|='|'>|\">)( )(https?|ftp)", "$1$3")
           .replaceAll("[^=\"|^='|^'>|^\">](https?://|ftp://)([-a-zA-Z0-9+&@#/%?=~_|!:,.;]*[-a-zA-Z0-9+&@#/%=~_|])",
                       "<a target=\"_blank\" href=\"$1$2\">$1$2</a>");
      s = s.replaceAll("&apos;", "'");
    } catch (Exception e) {
      LOG.error("Failed to convert HTML" + e.getMessage());
    }
    return s;
  }

  /**
   * Sends a mail template's content to a lead.
   *
   * @param templateName the name of the mail template, for the logs
   * @return {@code true} when the mail was handed to the {@link MailService},
   *         {@code false} when it was not sent: mailing disabled, lead
   *         suspended or outside the allowed domain, no sender, or a
   *         {@value #RESOURCE_PLACEHOLDER} or {@code $RESOURCE_NAME}
   *         placeholder with no resource to put in it
   */
  public boolean sendMail(String templateName,
                          String content,
                          String subject,
                          LeadEntity lead,
                          String resource,
                          String resourceName) throws Exception {
    LeadCaptureSettings settings = leadCaptureSettingsService.getSettings();
    if (settings.isMailingEnabled()) {
      if (lead.getMarketingSuspended() == null || !lead.getMarketingSuspended()) {
        String allowedMailDomain = System.getProperty(ALLOWED_MAIL_DOMAIN);
        if (StringUtils.isEmpty(allowedMailDomain) || lead.getMail().contains(allowedMailDomain)) {
          if (StringUtils.isBlank(resource)
              && (StringUtils.contains(content, RESOURCE_PLACEHOLDER) || StringUtils.contains(subject, RESOURCE_PLACEHOLDER))) {
            LOG.warn("Mail template {} not sent to lead {}: it uses {} or $RESOURCE_NAME and no resource was resolved for this mail",
                     templateName,
                     lead.getId(),
                     RESOURCE_PLACEHOLDER);
            return false;
          }
          if (settings.getSenderMail() != null) {
            Message message = new Message();
            message.setFrom(settings.getSenderMail());
            message.setTo(lead.getMail());
            message.setMimeType("text/html");
            subject = StringUtils.replace(subject, "$RESOURCE_NAME", resourceName);
            message.setSubject(StringCommonUtils.decodeSpecialCharToHTMLnumber(subject));
            message.setBody(getContentEmail(content, lead, resource, resourceName));
            mailService.sendMessage(message);
            return true;
          } else {
            LOG.warn("Mail sender adress is not defined, cannot send mail to lead {}", lead.getId());
          }
        } else {
          LOG.warn("Cannot send mail to lead{}, mail domain not allowed", lead.getId());
        }

      } else {
        LOG.warn("Cannot send mail to lead{}, lead marketing suspended", lead.getId());
      }
    } else {
      LOG.warn("Cannot send mail to lead{}, mailing disabled", lead.getId());
    }
    return false;
  }

  public String getContentEmail(String content, LeadEntity lead, String resource, String resourceName) {
    String content_ = StringUtils.replace(content, "$FIRST_NAME", Utils.toHtmlText(lead.getFirstName()));
    content_ = StringUtils.replace(content_, "$LAST_NAME", Utils.toHtmlText(lead.getLastName()));
    content_ = StringUtils.replace(content_, "$MAIL", Utils.toHtmlText(lead.getMail()));
    content_ = StringUtils.replace(content_, "$RESOURCE_NAME", resourceName);
    content_ = StringUtils.replace(content_, "$RESOURCE", resource);
    content_ = StringUtils.replace(content_, "$UNSUBSCRIBE_URL", leadCaptureSettingsService.getSettings().getUnsubscribeUrl());
    return convertCodeHTML(content_);
  }

}
