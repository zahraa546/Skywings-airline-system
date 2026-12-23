package airlinesystem.utils;

import airlinesystemModels.Booking;
import airlinesystemModels.Flight;
import airlinesystemModels.Passenger;
import airlinesystemModels.Service;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.List;

/**
 * Builds a one-page PDF e-ticket for a confirmed booking.
 *
 * REQUIRES the iText 5 library to be added to the project - see the "Add JAR" steps
 * given alongside this file. Uses the classic com.itextpdf:itextpdf:5.5.13.3 API
 * (single jar, no extra dependencies), NOT the newer iText 7 (different package names).
 */
public final class PdfTicketGenerator {

    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("hh:mm a");

    private static final BaseColor BRAND_BG = new BaseColor(11, 17, 32);
    private static final BaseColor BRAND_ACCENT = new BaseColor(56, 189, 248);
    private static final BaseColor TEXT_LIGHT = BaseColor.WHITE;
    private static final BaseColor TEXT_MUTED = new BaseColor(148, 163, 184);

    private PdfTicketGenerator() {}

    /**
     * Generates the PDF and saves it to {@code <user.home>/AirlineTickets/ticket_BK<id>.pdf}.
     * Returns the generated File, or throws on failure.
     */
    public static File generateTicket(Booking booking, Flight flight, Passenger passenger) throws Exception {
        return generateTicket(booking, flight, passenger, Collections.emptyList());
    }

    /** Same as above, but also lists any optional extra services added to the booking. */
    public static File generateTicket(Booking booking, Flight flight, Passenger passenger, List<Service> extras) throws Exception {
        File outDir = new File(System.getProperty("user.home"), "AirlineTickets");
        if (!outDir.exists()) outDir.mkdirs();
        File outFile = new File(outDir, "ticket_BK" + booking.getBookingId() + ".pdf");

        Document doc = new Document(PageSize.A5, 30, 30, 30, 30);
        PdfWriter.getInstance(doc, new FileOutputStream(outFile));
        doc.open();

        Font titleFont = new Font(Font.FontFamily.HELVETICA, 20, Font.BOLD, TEXT_LIGHT);
        Font brandFont = new Font(Font.FontFamily.HELVETICA, 12, Font.BOLD, BRAND_ACCENT);
        Font labelFont = new Font(Font.FontFamily.HELVETICA, 9, Font.NORMAL, TEXT_MUTED);
        // The details table sits on the plain white page body (only the header
        // band above is dark) - it needs a dark value color, not TEXT_LIGHT
        // (white), which was invisible against the white page background.
        Font valueFont = new Font(Font.FontFamily.HELVETICA, 13, Font.BOLD, BaseColor.BLACK);
        Font footerFont = new Font(Font.FontFamily.HELVETICA, 8, Font.ITALIC, TEXT_MUTED);

        // Header band
        PdfPTable header = new PdfPTable(1);
        header.setWidthPercentage(100);
        PdfPCell headerCell = new PdfPCell();
        headerCell.setBackgroundColor(BRAND_BG);
        headerCell.setPadding(16);
        headerCell.setBorder(Rectangle.NO_BORDER);
        Paragraph brand = new Paragraph("SKYWINGS AIRLINES", brandFont);
        Paragraph title = new Paragraph("E-Ticket / Boarding Confirmation", titleFont);
        headerCell.addElement(brand);
        headerCell.addElement(title);
        header.addCell(headerCell);
        doc.add(header);
        doc.add(new Paragraph(" "));

        // Route summary
        Paragraph route = new Paragraph(
                flight.getDeparture() + "   ->   " + flight.getDestination(),
                new Font(Font.FontFamily.HELVETICA, 18, Font.BOLD, BaseColor.BLACK));
        doc.add(route);
        doc.add(new Paragraph(" "));

        PdfPTable details = new PdfPTable(2);
        details.setWidthPercentage(100);
        details.setSpacingBefore(4);

        addDetailRow(details, "BOOKING REF", "BK" + booking.getBookingId(), labelFont, valueFont);
        addDetailRow(details, "PASSENGER", passenger.getFullName(), labelFont, valueFont);
        addDetailRow(details, "FLIGHT", "Flight #" + flight.getFlightId(), labelFont, valueFont);
        addDetailRow(details, "DATE", String.valueOf(flight.getFlightDate()), labelFont, valueFont);
        addDetailRow(details, "TIME", flight.getFlightTime() == null ? "-" : TIME_FORMAT.format(flight.getFlightTime()), labelFont, valueFont);
        java.time.LocalDateTime arrival = flight.getEstimatedArrivalDateTime();
        addDetailRow(details, "ARRIVAL", arrival == null ? "-" :
                arrival.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, hh:mm a")), labelFont, valueFont);
        addDetailRow(details, "SEAT", booking.getSeatNumber(), labelFont, valueFont);
        String pdfSeatClass = booking.getSeatClass();
        String pdfClassLabel = "FIRST".equalsIgnoreCase(pdfSeatClass) ? "First Class"
                : "BUSINESS".equalsIgnoreCase(pdfSeatClass) ? "Business Class" : "Economy";
        addDetailRow(details, "CLASS", pdfClassLabel, labelFont, valueFont);
        addDetailRow(details, "STATUS", booking.getStatus(), labelFont, valueFont);
        addDetailRow(details, "TOTAL PAID", "$" + (booking.getPricePaid() == null ? "0.00" :
                booking.getPricePaid().setScale(2, RoundingMode.HALF_UP)), labelFont, valueFont);

        doc.add(details);

        if (extras != null && !extras.isEmpty()) {
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("OPTIONAL EXTRAS", labelFont));
            PdfPTable extrasTable = new PdfPTable(2);
            extrasTable.setWidthPercentage(100);
            extrasTable.setSpacingBefore(4);
            for (Service extra : extras) {
                addDetailRow(extrasTable, extra.getName(),
                        "$" + extra.getPrice().setScale(2, RoundingMode.HALF_UP), labelFont, valueFont);
            }
            doc.add(extrasTable);
        }

        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Please arrive at the airport at least 2 hours before departure. " +
                "This ticket must be presented, along with valid ID, at check-in.", footerFont));

        doc.close();
        return outFile;
    }

    private static void addDetailRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBorder(Rectangle.BOTTOM);
        labelCell.setBorderColor(new BaseColor(226, 232, 240));
        labelCell.setPaddingBottom(2);
        labelCell.setPaddingTop(8);

        PdfPCell valueCell = new PdfPCell(new Phrase(value == null ? "-" : value, valueFont));
        valueCell.setBorder(Rectangle.BOTTOM);
        valueCell.setBorderColor(new BaseColor(226, 232, 240));
        valueCell.setPaddingBottom(2);
        valueCell.setPaddingTop(8);
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);

        table.addCell(labelCell);
        table.addCell(valueCell);
    }
}