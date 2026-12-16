/**
 * Copyright (c) 2021 by
 * - Bundesanstalt für Gewässerkunde
 * - Björnsen Beratende Ingenieure GmbH
 * All rights reserved.
 *
 * This file is Free Software under the under the terms of the
 * GNU Lesser General Public License (LGPL >=v3)
 * and comes with ABSOLUTELY NO WARRANTY! Check out the
 * documentation coming with HydPy for details.
 */
package org.hydpy.openda.server;

import java.io.PrintStream;
import java.io.StringReader;

import org.apache.hc.client5.http.impl.classic.AbstractHttpClientResponseHandler;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * @author Gernot Belger
 */
final class JsonResponseHandler extends AbstractHttpClientResponseHandler<JSONObject>
{
  private final PrintStream m_debugOut;

  private final int m_jsonIndent;

  public JsonResponseHandler( final PrintStream debugOut, final int jsonIndent )
  {
    m_debugOut = debugOut;
    m_jsonIndent = jsonIndent;
  }

  @Override
  public JSONObject handleEntity( final HttpEntity entity )
  {
    String content = null;

    try
    {
      content = EntityUtils.toString( entity );

      m_debugOut.println( "Received from HydPy Server:" );
      m_debugOut.println( content );

      final StringReader reader = new StringReader( content );

      final JSONTokener tokenizer = new JSONTokener( reader );
      final JSONObject json = new JSONObject( tokenizer );

      // REMARK: print content formatted, if we were able to parse it
      m_debugOut.println( "Received from HydPy Server:" );
      m_debugOut.println( json.toString( m_jsonIndent ) );

      return json;
    }
    catch( final Exception e )
    {
      e.printStackTrace();

      if( content != null )
      {
        // REMARK: print content unformatted, if we were able to receive it
        m_debugOut.println( "Received from HydPy Server:" );
        m_debugOut.println( content );
      }

      throw new HydPyServerException( "Failed to read HydPy-Server response", e );
    }
  }
}