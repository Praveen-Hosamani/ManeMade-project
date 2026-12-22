import emailjs from '@emailjs/browser';

const SERVICE_ID = import.meta.env.VITE_EMAILJS_SERVICE_ID || 'service_qqf6n9d';
const TEMPLATE_ID = import.meta.env.VITE_EMAILJS_TEMPLATE_ID || 'template_7cfyzkn';
const PUBLIC_KEY = import.meta.env.VITE_EMAILJS_PUBLIC_KEY || 'CcrjhReMTk90_5U-O';

emailjs.init(PUBLIC_KEY);

export const sendOTPEmail = async (email, otp) => {
  try {
    const templateParams = {
      to_email: email,
      email,
      user_email: email,
      reply_to: email,
      otp_code: otp,
      otp,
      code: otp,
      project_name: 'Mane Made',
      message: `Your Mane Made OTP is ${otp}. It expires in 5 minutes.`
    };

    const response = await emailjs.send(
      SERVICE_ID,
      TEMPLATE_ID,
      templateParams,
      PUBLIC_KEY
    );

    return { success: true, response };
  } catch (error) {
    console.error('EmailJS Error:', error);
    return { success: false, error };
  }
};
